// src/main/java/com/smart/attendance/service/GeofenceMonitorService.java
package com.smart.attendance.service;

import com.smart.attendance.dto.LocationHeartbeatRequest;
import com.smart.attendance.model.Attendance;
import com.smart.attendance.model.LocationHeartbeat;
import com.smart.attendance.model.Session;
import com.smart.attendance.repository.AttendanceRepository;
import com.smart.attendance.repository.LocationHeartbeatRepository;
import com.smart.attendance.repository.SessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Tracks GPS heartbeats during an active session.
 *
 * Rules:
 *   • Student must ping every ~60 s from the frontend.
 *   • If GPS is disabled OR student is outside the geofence radius
 *     continuously for >= OUT_THRESHOLD_MINUTES → auto-flag + mark ABSENT.
 *   • A single ping back inside the geofence resets the out-of-zone timer.
 *   • The scheduled job runs every 2 minutes to catch students who simply
 *     stopped sending heartbeats (app backgrounded / killed).
 */
@Service
public class GeofenceMonitorService {

    private static final Logger log = LoggerFactory.getLogger(GeofenceMonitorService.class);

    /** Minutes outside geofence before auto-flagging. */
    private static final int OUT_THRESHOLD_MINUTES = 10;

    /** Minutes of silence (no heartbeat at all) before treating as GPS_OFF. */
    private static final int SILENCE_THRESHOLD_MINUTES = 12;

    private final LocationHeartbeatRepository heartbeatRepo;
    private final AttendanceRepository        attendanceRepo;
    private final SessionRepository           sessionRepo;

    public GeofenceMonitorService(LocationHeartbeatRepository heartbeatRepo,
                                  AttendanceRepository        attendanceRepo,
                                  SessionRepository           sessionRepo) {
        this.heartbeatRepo = heartbeatRepo;
        this.attendanceRepo = attendanceRepo;
        this.sessionRepo    = sessionRepo;
    }

    // ══════════════════════════════════════════════════════════════════════
    // PUBLIC — called by LocationController on each frontend ping
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    public LocationHeartbeat recordHeartbeat(LocationHeartbeatRequest req) {

        Session session = sessionRepo.findById(req.getSessionId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Session not found: " + req.getSessionId()));

        LocationHeartbeat hb = new LocationHeartbeat();
        hb.setSessionId(req.getSessionId());
        hb.setStudentId(req.getStudentId());
        hb.setLatitude(req.getLatitude()  != null ? req.getLatitude()  : 0.0);
        hb.setLongitude(req.getLongitude() != null ? req.getLongitude() : 0.0);
        hb.setAccuracyMeters(req.getAccuracyMeters());

        // ── GPS disabled / no coords ──────────────────────────────────────
        boolean gpsOff = Boolean.TRUE.equals(req.getGpsDisabled())
                || (req.getLatitude()  == null || req.getLatitude()  == 0.0)
                && (req.getLongitude() == null || req.getLongitude() == 0.0);

        if (gpsOff) {
            hb.setDistanceMeters(null);
            hb.setInsideGeofence(false);
            hb.setStatus("GPS_OFF");
            log.warn("GPS_OFF heartbeat — student {} in session {}",
                    req.getStudentId(), req.getSessionId());
        } else {
            // ── Compute distance from session centre ──────────────────────
            double dist = haversineMeters(
                    session.getLatitude(),  session.getLongitude(),
                    req.getLatitude(),      req.getLongitude());
            double radius = session.getRadiusMeters() > 0 ? session.getRadiusMeters() : 100.0;
            boolean inside = dist <= radius;

            hb.setDistanceMeters(dist);
            hb.setInsideGeofence(inside);
            hb.setStatus(inside ? "ACTIVE" : "OUT");

            if (!inside) {
                log.warn("OUT heartbeat — student {} is {}m from session {} (radius {}m)",
                req.getStudentId(), Math.round(dist), req.getSessionId(), radius);
            }
        }

        LocationHeartbeat saved = heartbeatRepo.save(hb);

        // ── Immediately evaluate if this ping makes things critical ───────
        evaluateStudent(req.getSessionId(), req.getStudentId(), session);

        return saved;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SCHEDULED — catches silent students (app killed, phone dead)
    // Runs every 2 minutes.
    // ══════════════════════════════════════════════════════════════════════

    @Scheduled(fixedDelay = 120_000)
    @Transactional
    public void runScheduledCheck() {
        List<Session> activeSessions = sessionRepo.findByActiveTrue();
        if (activeSessions.isEmpty()) return;

        log.debug("GeofenceMonitor scheduled check — {} active sessions", activeSessions.size());

        for (Session session : activeSessions) {
            List<Long> studentIds = heartbeatRepo
                    .findDistinctStudentIdsBySessionId(session.getId());

            for (Long studentId : studentIds) {
                evaluateStudent(session.getId(), studentId, session);
            }

            // Check for silent students — those who checked in but stopped pinging
            checkSilentStudents(session);
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // PRIVATE — core evaluation logic
    // ══════════════════════════════════════════════════════════════════════

    private void evaluateStudent(Long sessionId, Long studentId, Session session) {
        // Already flagged/absent by geofence? Skip.
        Optional<Attendance> attendanceOpt =
                attendanceRepo.findBySessionIdAndStudentId(sessionId, studentId);

        if (attendanceOpt.isEmpty()) return;
        Attendance attendance = attendanceOpt.get();

        // Don't override PRESENT (fully finalized) or already geo-flagged
        if ("PRESENT".equals(attendance.getFinalStatus())
                && Boolean.TRUE.equals(attendance.isHeartbeatCompleted())) {
            return;
        }
        if ("GEO_ABSENT".equals(attendance.getFinalStatus())) return;

        // ── Count continuous out-of-zone time ─────────────────────────────
        LocalDateTime threshold = LocalDateTime.now()
                .minusMinutes(OUT_THRESHOLD_MINUTES);

        List<LocationHeartbeat> outPings =
                heartbeatRepo.findOutPingsSince(sessionId, studentId, threshold);

        if (outPings.isEmpty()) return; // all good

        // Find how long the continuous out-of-zone streak is
        // (gaps > 90 s in the out-pings break the streak)
        long continuousOutMinutes = computeContinuousOutMinutes(outPings);

        if (continuousOutMinutes >= OUT_THRESHOLD_MINUTES) {
            flagStudentAbsent(attendance, continuousOutMinutes,
                    outPings.get(0).getStatus());
        }
    }

    private void checkSilentStudents(Session session) {
        // Students who checked in but sent no heartbeat in SILENCE_THRESHOLD_MINUTES
        List<Attendance> sessionAttendances =
                attendanceRepo.findBySessionId(session.getId());

        LocalDateTime silenceCutoff = LocalDateTime.now()
                .minusMinutes(SILENCE_THRESHOLD_MINUTES);

        for (Attendance a : sessionAttendances) {
            if ("GEO_ABSENT".equals(a.getFinalStatus())) continue;
            if ("PRESENT".equals(a.getFinalStatus())
                    && Boolean.TRUE.equals(a.isHeartbeatCompleted())) continue;

            Optional<LocationHeartbeat> lastPing = heartbeatRepo
                    .findTopBySessionIdAndStudentIdOrderByPingedAtDesc(
                            session.getId(), a.getStudentId());

            if (lastPing.isEmpty()) continue; // no heartbeats yet — skip

            if (lastPing.get().getPingedAt().isBefore(silenceCutoff)) {
                long silentMinutes = ChronoUnit.MINUTES.between(
                        lastPing.get().getPingedAt(), LocalDateTime.now());
                log.warn("Silent student {} in session {} — no ping for {} min",
                        a.getStudentId(), session.getId(), silentMinutes);
                flagStudentAbsent(a, silentMinutes, "GPS_SILENT");
            }
        }
    }

    @Transactional
    protected void flagStudentAbsent(Attendance attendance,
                                     long outMinutes,
                                     String reason) {
        String oldStatus = attendance.getFinalStatus();

        attendance.setFinalStatus("GEO_ABSENT");
        attendance.setStatus("ABSENT");
        attendance.setHeartbeatCompleted(false);

        // Append to fraud flags
        String newFlag = "GEO_FLAGGED:" + reason + "_" + outMinutes + "min";
        String existing = attendance.getFraudFlags();
        attendance.setFraudFlags(
                existing != null && !existing.isBlank()
                        ? existing + "," + newFlag
                        : newFlag);

        // Boost fraud score
        int current = attendance.getFraudScore() != null ? attendance.getFraudScore() : 0;
        attendance.setFraudScore(Math.min(100, current + 40));
        attendance.setFlaggedForFraud(true);

        attendanceRepo.save(attendance);

        log.warn("GEO_ABSENT: student {} in session {} — was {} → GEO_ABSENT " +
                 "(reason={}, outMinutes={})",
                attendance.getStudentId(), attendance.getSessionId(),
                oldStatus, reason, outMinutes);
    }

    // ── Compute longest continuous out-of-zone streak in minutes ──────────

    private long computeContinuousOutMinutes(List<LocationHeartbeat> outPings) {
        if (outPings.isEmpty()) return 0;
        if (outPings.size() == 1) return 0;

        // outPings is sorted ASC by pingedAt
        LocalDateTime streakStart = outPings.get(0).getPingedAt();
        LocalDateTime streakEnd   = outPings.get(0).getPingedAt();
        long maxStreak = 0;

        for (int i = 1; i < outPings.size(); i++) {
            LocalDateTime prev = outPings.get(i - 1).getPingedAt();
            LocalDateTime curr = outPings.get(i).getPingedAt();
            long gap = ChronoUnit.SECONDS.between(prev, curr);

            if (gap > 90) {
                // Gap > 90 s breaks the streak — reset
                maxStreak  = Math.max(maxStreak,
                        ChronoUnit.MINUTES.between(streakStart, streakEnd));
                streakStart = curr;
            }
            streakEnd = curr;
        }
        maxStreak = Math.max(maxStreak,
                ChronoUnit.MINUTES.between(streakStart, streakEnd));
        return maxStreak;
    }

    // ── Haversine ─────────────────────────────────────────────────────────

    private double haversineMeters(double lat1, double lon1,
                                   double lat2, double lon2) {
        final int R = 6_371_000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}