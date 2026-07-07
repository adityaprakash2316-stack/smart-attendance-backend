package com.smart.attendance.service;

import com.smart.attendance.dto.OverrideRequest;
import com.smart.attendance.dto.SessionExportRow;
import com.smart.attendance.dto.SubjectAttendanceSummary;
import com.smart.attendance.dto.TrustScoreRequest;
import com.smart.attendance.dto.TrustScoreResponse;
import com.smart.attendance.model.Attendance;
import com.smart.attendance.model.BehavioralPattern;
import com.smart.attendance.model.SecuritySettings;
import com.smart.attendance.model.Session;
import com.smart.attendance.model.Student;
import com.smart.attendance.repository.AttendanceRepository;
import com.smart.attendance.repository.SecuritySettingsRepository;
import com.smart.attendance.repository.SessionRepository;
import com.smart.attendance.repository.StudentRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class AttendanceService {

    private static final Logger log = LoggerFactory.getLogger(AttendanceService.class);

    private static final int TIME_WINDOW_MINUTES  = 5;
    private static final int FLAG_THRESHOLD       = 50;
    private static final int FRAUD_FLAG_THRESHOLD = 40;
    private static final int DEFAULT_PASS_THRESHOLD = 60;

    private final AttendanceRepository       attendanceRepo;
    private final SessionRepository          sessionRepo;
    private final StudentRepository          studentRepo;
    private final TrustScoringService        trustScoringService;
    private final BehavioralPatternService   patternService;
    private final SecuritySettingsRepository securitySettingsRepo;

    public AttendanceService(AttendanceRepository       attendanceRepo,
                             SessionRepository          sessionRepo,
                             StudentRepository          studentRepo,
                             TrustScoringService        trustScoringService,
                             BehavioralPatternService   patternService,
                             SecuritySettingsRepository securitySettingsRepo) {
        this.attendanceRepo       = attendanceRepo;
        this.sessionRepo          = sessionRepo;
        this.studentRepo          = studentRepo;
        this.trustScoringService  = trustScoringService;
        this.patternService       = patternService;
        this.securitySettingsRepo = securitySettingsRepo;
    }

    // ══════════════════════════════════════════════════════════════════════
    // BASIC FINDERS
    // ══════════════════════════════════════════════════════════════════════

    public List<Attendance> findAll() { return attendanceRepo.findAll(); }

    public Optional<Attendance> findById(Long id) {
        if (id == null) return Optional.empty();
        return attendanceRepo.findById(id);
    }

    public List<Attendance> findByStudentId(Long studentId) {
        if (studentId == null) return List.of();
        return attendanceRepo.findByStudentId(studentId);
    }

    public List<Attendance> findBySessionId(Long sessionId) {
        if (sessionId == null) return List.of();
        return attendanceRepo.findBySessionId(sessionId);
    }

    public long countBySessionId(Long sessionId) {
        if (sessionId == null) return 0;
        return attendanceRepo.countBySessionId(sessionId);
    }

    public long countPresentBySessionId(Long sessionId) {
        if (sessionId == null) return 0;
        return attendanceRepo.countPresentBySessionId(sessionId);
    }

    public long countTempPresentBySessionId(Long sessionId) {
        if (sessionId == null) return 0;
        return attendanceRepo.countTempPresentBySessionId(sessionId);
    }

    public List<Attendance> findByDate(LocalDate date) {
        if (date == null) return List.of();
        return attendanceRepo.findByDate(date);
    }

    public Optional<Attendance> findBySessionIdAndStudentId(Long sessionId, Long studentId) {
        return attendanceRepo.findBySessionIdAndStudentId(sessionId, studentId);
    }

    // ══════════════════════════════════════════════════════════════════════
    // WIFI PEERS
    // ══════════════════════════════════════════════════════════════════════

    public long countActiveStudentsOnWifi(Long sessionId, Long excludeStudentId) {
        if (sessionId == null) return 0;

        List<Attendance> allInSession = attendanceRepo.findBySessionId(sessionId);

        long count = allInSession.stream()
            .filter(a -> "TEMP_PRESENT".equalsIgnoreCase(a.getFinalStatus())
                      || "PRESENT".equalsIgnoreCase(a.getFinalStatus()))
            .filter(Attendance::isOnWifi)
            .filter(a -> excludeStudentId == null || !Objects.equals(a.getStudentId(), excludeStudentId))
            .map(Attendance::getStudentId)
            .distinct()
            .count();

        log.debug("WiFi peer count for session={} exclude={}: {} peers found (total in session={})",
            sessionId, excludeStudentId, count, allInSession.size());

        return count;
    }

    // ══════════════════════════════════════════════════════════════════════
    // CHECK-IN
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    public Attendance checkIn(Attendance attendance, String studentIp) {

        Long sessionId = attendance.getSessionId();

        Session session = sessionRepo.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found: " + sessionId));

        if (!session.isActive()) {
            throw new IllegalStateException("Session has already ended.");
        }

        if (attendanceRepo.findBySessionIdAndStudentId(sessionId, attendance.getStudentId()).isPresent()) {
            throw new IllegalStateException("You have already checked in for this session.");
        }

        int passThreshold = securitySettingsRepo.findTopByOrderByUpdatedAtDesc()
                .map(SecuritySettings::getMinTrustScore)
                .orElse(DEFAULT_PASS_THRESHOLD);

        log.debug("Using minTrustScore={} as PRESENT threshold", passThreshold);

        LocalDateTime now = LocalDateTime.now();
        attendance.setSubmittedAt(now);
        attendance.setStudentIp(studentIp);
        attendance.setHeartbeatCompleted(false);

        log.info("CheckIn signal fields — student={} onWifi={} networkType={} wifiPeers={} meshPeers={} rssi={}",
            attendance.getStudentId(),
            attendance.isOnWifi(),
            attendance.getNetworkType(),
            attendance.getWifiPeers(),
            attendance.getMeshPeers(),
            attendance.getAverageRssi());

        if (session.getStartTime() != null) {
            LocalDateTime deadline = session.getStartTime().plusMinutes(TIME_WINDOW_MINUTES);
            if (now.isAfter(deadline)) {
                attendance.setLateSubmission(true);
                log.warn("Late submission — student {} in session {}", attendance.getStudentId(), sessionId);
            }
        }

        String teacherIp = session.getTeacherIp();
        if (teacherIp != null && studentIp != null) {
            if (!extractSubnet(teacherIp).equals(extractSubnet(studentIp))) {
                attendance.setIpMismatch(true);
                log.warn("IP mismatch — student {}", attendance.getStudentId());
            }
        }

        BehavioralPattern pattern = patternService.findOrCreate(attendance.getStudentId());

        TrustScoreRequest  scoreReq  = buildScoreRequest(attendance, session);
        TrustScoreResponse scoreResp = trustScoringService.calculate(scoreReq, pattern);

        int serverScore = scoreResp.getTotalScore();
        attendance.setTrustScore(serverScore);
        attendance.setTrustLevel(scoreResp.getTrustLevel());
        attendance.setTrustExplanation(scoreResp.getExplanation());

        attendance.setSpatialAnchorScore(scoreResp.getSpatialAnchorScore());
        attendance.setNetworkLinkScore(scoreResp.getNetworkLinkScore());
        attendance.setSignalGhostsScore(scoreResp.getSignalGhostsScore());
        attendance.setMeshPulseScore(scoreResp.getMeshPulseScore());
        attendance.setSignalPurityScore(scoreResp.getSignalPurityScore());
        attendance.setBiometricGhostScore(scoreResp.getBiometricGhostScore());
        attendance.setPatternShadowScore(scoreResp.getPatternShadowScore());

        if (scoreResp.isScoreManipulated()) {
            attendance.setScoreManipulated(true);
            log.warn("Score manipulation detected — student {} claimed {} but server scored {}",
                    attendance.getStudentId(), scoreResp.getClientScore(), serverScore);
        }

        // ── Assign status using the live passThreshold from SecuritySettings ──
        if (serverScore >= passThreshold) {
            attendance.setStatus("TEMP_PRESENT");
            attendance.setFinalStatus("TEMP_PRESENT");
        } else if (serverScore >= FLAG_THRESHOLD) {
            attendance.setStatus("TEMP_PRESENT");
            attendance.setFinalStatus("FLAGGED");
        } else {
            attendance.setStatus("ABSENT");
            attendance.setFinalStatus("ABSENT");
        }

        log.info("Check-in {} (trust={}, threshold={}, level={}) — student {} in session {}",
                attendance.getFinalStatus(), serverScore, passThreshold,
                scoreResp.getTrustLevelName(), attendance.getStudentId(), sessionId);

        if (!"ABSENT".equals(attendance.getFinalStatus())) {
            runFraudAnalysis(attendance, session, studentIp);
        }

        if (!Boolean.TRUE.equals(attendance.isLivenessVerified())) {
            int current = attendance.getFraudScore() != null ? attendance.getFraudScore() : 0;
            attendance.setFraudScore(current + 20);
            String noLiveness = "NO_LIVENESS_CHECK";
            attendance.setFraudFlags(
                attendance.getFraudFlags() != null && !attendance.getFraudFlags().isBlank()
                    ? attendance.getFraudFlags() + "," + noLiveness : noLiveness);
        }

        if (Boolean.TRUE.equals(attendance.isScoreManipulated())) {
            int current = attendance.getFraudScore() != null ? attendance.getFraudScore() : 0;
            attendance.setFraudScore(Math.min(100, current + 30));
            String flag = "SCORE_MANIPULATION:client=" + scoreResp.getClientScore()
                        + "_server=" + serverScore;
            attendance.setFraudFlags(
                attendance.getFraudFlags() != null && !attendance.getFraudFlags().isBlank()
                    ? attendance.getFraudFlags() + "," + flag : flag);
        }

        attendance.setFlaggedForFraud(
            attendance.getFraudScore() != null && attendance.getFraudScore() >= FRAUD_FLAG_THRESHOLD);

        Attendance saved = attendanceRepo.save(attendance);
        patternService.learn(saved);
        return saved;
    }

    // ══════════════════════════════════════════════════════════════════════
    // BUILD TRUST SCORE REQUEST
    // ══════════════════════════════════════════════════════════════════════

    private TrustScoreRequest buildScoreRequest(Attendance a, Session session) {
        TrustScoreRequest req = new TrustScoreRequest();

        req.setStudentId(a.getStudentId());
        req.setSessionId(a.getSessionId());

        req.setInsideGeofence(a.isInsideGeofence());
        req.setLatitude(a.getLatitude());
        req.setLongitude(a.getLongitude());

        Double sessionLat = session.getLatitude();
        Double sessionLon = session.getLongitude();
        boolean sessionHasGps = sessionLat != null && sessionLat != 0.0
                             && sessionLon != null && sessionLon != 0.0;

        if (sessionHasGps) {
            req.setSessionLatitude(sessionLat);
            req.setSessionLongitude(sessionLon);
            log.debug("Geofence centre: ({}, {}) radius={}m",
                    sessionLat, sessionLon, session.getRadiusMeters());
        } else {
            req.setSessionLatitude(null);
            req.setSessionLongitude(null);
            log.warn("Session {} has no GPS anchor — trusting client insideGeofence={}",
                    session.getId(), a.isInsideGeofence());
        }

        double radiusMeters = session.getRadiusMeters();
        req.setRadiusMeters(radiusMeters > 0 ? (int) radiusMeters : 100);

        req.setOnWifi(a.isOnWifi());
        req.setNetworkType(a.getNetworkType());
        req.setSessionWifiBssid(session.getWifiBssid());

        req.setWifiPeers(a.getWifiPeers());
        req.setMeshPeers(a.getMeshPeers());

        req.setAverageRssi(a.getAverageRssi());

        req.setLivenessVerified(a.isLivenessVerified());
        req.setLivenessChallenge(a.getLivenessChallenge());

        req.setClientTrustScore(a.getTrustScore());

        return req;
    }

    // ══════════════════════════════════════════════════════════════════════
    // FRAUD ANALYSIS
    // ══════════════════════════════════════════════════════════════════════

    private void runFraudAnalysis(Attendance a, Session session, String studentIp) {
        int fraudScore = 0;
        List<String> flags = new ArrayList<>();

        List<Attendance> recentHistory = attendanceRepo
            .findByStudentIdOrderByCheckedInAtDesc(a.getStudentId());

        if (!recentHistory.isEmpty()) {
            Attendance last = recentHistory.get(0);
            if (last.getLatitude() != null && last.getSubmittedAt() != null && a.getLatitude() != null) {
                long minutesApart = ChronoUnit.MINUTES.between(last.getSubmittedAt(), LocalDateTime.now());
                if (minutesApart <= 10) {
                    double dist = haversineKm(last.getLatitude(), last.getLongitude(),
                                             a.getLatitude(), a.getLongitude());
                    if (dist > 1.0) {
                        fraudScore += 35;
                        flags.add("IMPOSSIBLE_TRAVEL:" + String.format("%.2f", dist) + "km_in_" + minutesApart + "min");
                    }
                }
            }
        }

        if (a.getLatitude() != null && a.getSessionId() != null) {
            List<Attendance> sameSession = attendanceRepo.findBySessionId(a.getSessionId());
            boolean exactGpsMatch = sameSession.stream()
                .filter(x -> !Objects.equals(x.getStudentId(), a.getStudentId()))
                .anyMatch(x -> x.getLatitude() != null && x.getLongitude() != null
                    && Math.abs(x.getLatitude()  - a.getLatitude())  < 0.000001
                    && Math.abs(x.getLongitude() - a.getLongitude()) < 0.000001);
            if (exactGpsMatch) { fraudScore += 40; flags.add("GPS_DUPLICATE"); }

            long sameNetCount = sameSession.stream()
                .filter(x -> !Objects.equals(x.getStudentId(), a.getStudentId()))
                .filter(x -> x.getNetworkType() != null && x.getNetworkType().equals(a.getNetworkType()))
                .count();
            if (sameNetCount >= 3) { fraudScore += 20; flags.add("SHARED_NETWORK:" + sameNetCount + "_others"); }
        }

        if (!recentHistory.isEmpty()) {
            double avgTrust = recentHistory.stream().limit(5)
                .mapToInt(Attendance::getTrustScore).average().orElse(0);
            if (a.getTrustScore() > avgTrust + 30 && avgTrust > 0) {
                fraudScore += 25;
                flags.add("TRUST_SPIKE:score_" + a.getTrustScore() + "_vs_avg_" + (int) avgTrust);
            }
        }

        if (Boolean.TRUE.equals(a.isLateSubmission())) { fraudScore += 10; flags.add("LATE_SUBMISSION"); }
        if (Boolean.TRUE.equals(a.isIpMismatch()))     { fraudScore += 15; flags.add("IP_MISMATCH"); }

        a.setFraudScore(Math.min(100, fraudScore));
        a.setFraudFlags(flags.isEmpty() ? null : String.join(",", flags));
        a.setFlaggedForFraud(fraudScore >= FRAUD_FLAG_THRESHOLD);

        if (fraudScore >= FRAUD_FLAG_THRESHOLD) {
            log.warn("Fraud detected (score={}) for student {} — flags: {}",
                    fraudScore, a.getStudentId(), flags);
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // FINALIZE
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    public Attendance finalizeAttendance(Long id) {
        Attendance record = attendanceRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Attendance record not found: " + id));

        if ("PRESENT".equalsIgnoreCase(record.getFinalStatus())) return record;

        if ("ABSENT".equalsIgnoreCase(record.getFinalStatus())) {
            throw new IllegalStateException("Cannot finalize an ABSENT record.");
        }

        record.setFinalStatus("PRESENT");
        record.setHeartbeatCompleted(true);
        record.setFinalizedAt(LocalDateTime.now());

        Attendance saved = attendanceRepo.save(record);
        log.info("Finalized attendance {} → PRESENT (student={})", id, record.getStudentId());
        return saved;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SMART UPSERT SAVE
    //
    // FIX: Three bugs corrected here:
    //
    // 1. Missing return after keeping the existing record (lower-score case).
    //    The original code fell through to attendanceRepo.save(best) even when
    //    the existing record had a higher trust score, causing a spurious write.
    //    Now we return best immediately when incoming does not beat it.
    //
    // 2. Diagnostic logging: if save() is called with a null finalStatus we now
    //    log the full call stack so the entry point can be identified. A score
    //    > 0 with null finalStatus means the caller bypassed checkIn(); the log
    //    will expose which path that is without needing to change any other code.
    //
    // 3. We do NOT silently assign a fabricated finalStatus here. That would
    //    mask the real bug and could produce wrong statuses if SecuritySettings
    //    minTrustScore has been customised. The log is the fix; once the bad
    //    caller is identified it should be routed through checkIn() instead.
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    @NonNull
    public Attendance save(@NonNull Attendance incoming) {

        // ── Diagnostic: surface any caller that bypasses checkIn() ──
        if (incoming.getFinalStatus() == null) {
            log.warn("save() called with null finalStatus — student={} score={} caller={}",
                incoming.getStudentId(),
                incoming.getTrustScore(),
                Arrays.stream(Thread.currentThread().getStackTrace())
                      .skip(1).limit(8)
                      .map(StackTraceElement::toString)
                      .collect(Collectors.joining(" <- ")));
        }

        if (incoming.getStudentId() != null && incoming.getSessionId() != null) {
            Optional<Attendance> existing = attendanceRepo.findBySessionIdAndStudentId(
                    incoming.getSessionId(), incoming.getStudentId());

            if (existing.isPresent()) {
                Attendance best = existing.get();

                if (incoming.getTrustScore() > best.getTrustScore()) {
                    // Incoming beats the stored record — update in place
                    best.setTrustScore(incoming.getTrustScore());
                    best.setTrustLevel(incoming.getTrustLevel());
                    best.setFinalStatus(incoming.getFinalStatus());
                    best.setStatus(incoming.getStatus());
                    best.setVerified(incoming.isVerified());
                    best.setOnWifi(incoming.isOnWifi());
                    best.setMeshPeers(incoming.getMeshPeers());
                    best.setWifiPeers(incoming.getWifiPeers());
                    best.setNetworkType(incoming.getNetworkType());
                    best.setLatitude(incoming.getLatitude());
                    best.setLongitude(incoming.getLongitude());
                    best.setInsideGeofence(incoming.isInsideGeofence());
                    best.setAverageRssi(incoming.getAverageRssi());
                    return attendanceRepo.save(best);
                }

                // FIX (Bug #1): existing record wins — return it without saving.
                // The original code fell through to attendanceRepo.save(best) here,
                // issuing an unnecessary UPDATE on every lower-scored duplicate call.
                return best;
            }
        }

        return attendanceRepo.save(incoming);
    }

    @Transactional
    public void deleteById(Long id) {
        if (id != null) attendanceRepo.deleteById(id);
    }

    // ══════════════════════════════════════════════════════════════════════
    // TEACHER MANUAL OVERRIDE
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    public Attendance overrideAttendance(Long sessionId, Long studentId, OverrideRequest req) {
        Session session = sessionRepo.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found: " + sessionId));

        Attendance record = attendanceRepo.findBySessionIdAndStudentId(sessionId, studentId)
                .orElseGet(() -> {
                    Attendance a = new Attendance();
                    a.setSessionId(sessionId);
                    a.setStudentId(studentId);
                    a.setSubject(session.getSubject());
                    a.setClassroom(session.getClassroom());
                    a.setBatch(session.getBatch());
                    a.setStatus("ABSENT");
                    a.setDate(session.getStartTime() != null
                            ? session.getStartTime().toLocalDate() : LocalDate.now());
                    return a;
                });

        record.setFinalStatus(req.getStatus().toUpperCase());
        record.setOverriddenBy(req.getTeacherId());
        record.setOverrideReason(req.getReason());
        record.setOverriddenAt(LocalDateTime.now());
        record.setHeartbeatCompleted(true);

        return attendanceRepo.save(record);
    }

    // ══════════════════════════════════════════════════════════════════════
    // SUBJECT SUMMARY
    // ══════════════════════════════════════════════════════════════════════

    public List<SubjectAttendanceSummary> getSubjectSummary(Long studentId) {
        List<String> subjects = attendanceRepo.findDistinctSubjectsByStudentId(studentId);
        List<SubjectAttendanceSummary> result = new ArrayList<>();
        for (String subject : subjects) {
            long total   = attendanceRepo.countTotalByStudentIdAndSubject(studentId, subject);
            long present = attendanceRepo.countPresentByStudentIdAndSubject(studentId, subject);
            result.add(new SubjectAttendanceSummary(subject, total, present));
        }
        result.sort((a, b) -> a.getSubject().compareToIgnoreCase(b.getSubject()));
        return result;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SPOOF / FRAUD ALERTS
    // ══════════════════════════════════════════════════════════════════════

    public List<Attendance> findSpoofAlerts() {
        return attendanceRepo.findAll().stream()
                .filter(a -> a.getTrustScore() < FLAG_THRESHOLD
                          || "FLAGGED".equalsIgnoreCase(a.getFinalStatus())
                          || Boolean.TRUE.equals(a.isFlaggedForFraud()))
                .toList();
    }

    public List<Attendance> findFraudFlagged() {
        return attendanceRepo.findByFlaggedForFraudTrue();
    }

    // ══════════════════════════════════════════════════════════════════════
    // BACKFILL — one-time repair for records with null finalStatus
    //
    // Uses the live SecuritySettings threshold (same as checkIn) so that
    // the assigned status matches what checkIn() would have produced.
    // Expose temporarily via POST /attendance/admin/backfill-status, then
    // remove the endpoint (and this method) once the underlying bad caller
    // has been fixed and the DB is clean.
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    public int backfillNullFinalStatus() {
        // Read the same threshold checkIn() uses — do not hardcode
        int passThreshold = securitySettingsRepo.findTopByOrderByUpdatedAtDesc()
                .map(SecuritySettings::getMinTrustScore)
                .orElse(DEFAULT_PASS_THRESHOLD);

        List<Attendance> broken = attendanceRepo.findAll().stream()
                .filter(a -> a.getFinalStatus() == null)
                .collect(Collectors.toList());

        for (Attendance a : broken) {
            int score = a.getTrustScore();
            String status;
            if (score >= passThreshold) {
                status = "TEMP_PRESENT";
            } else if (score >= FLAG_THRESHOLD) {
                status = "FLAGGED";
            } else {
                status = "ABSENT";
            }
            a.setFinalStatus(status);
            a.setStatus(status);
            attendanceRepo.save(a);
            log.info("Backfilled finalStatus={} for attendance id={} student={} score={}",
                    status, a.getId(), a.getStudentId(), score);
        }

        log.info("Backfill complete — fixed {} attendance records (passThreshold={})",
                broken.size(), passThreshold);
        return broken.size();
    }

    // ══════════════════════════════════════════════════════════════════════
    // PREDICTIONS
    // ══════════════════════════════════════════════════════════════════════

    public static class StudentPrediction {
        public Long   studentId;
        public String studentName;
        public String batch;
        public int    currentPct;
        public int    predictedPct;
        public String riskLevel;
        public String trend;
        public int    classesNeeded;
    }

    public List<StudentPrediction> predictAll() {
        List<Student> students = studentRepo.findAll();
        List<StudentPrediction> predictions = new ArrayList<>();

        for (Student s : students) {
            List<Attendance> records = attendanceRepo.findByStudentIdOrderByCheckedInAtDesc(s.getId());
            if (records.isEmpty()) continue;

            StudentPrediction p = new StudentPrediction();
            p.studentId   = s.getId();
            p.studentName = s.getName();
            p.batch       = s.getBatch();

            int total   = records.size();
            int present = (int) records.stream()
                .filter(r -> "PRESENT".equals(r.getFinalStatus()) || "PRESENT".equals(r.getStatus()))
                .count();

            p.currentPct = total > 0 ? (present * 100 / total) : 0;

            List<Attendance> recent = records.stream().limit(10).collect(Collectors.toList());
            Collections.reverse(recent);
            double slope = computeSlope(recent);

            int    sessionsLeft     = 20;
            double projectedPresent = present + (slope * sessionsLeft);
            double projectedTotal   = total   + sessionsLeft;
            p.predictedPct = (int) Math.min(100, Math.max(0, (projectedPresent / projectedTotal) * 100));

            p.trend     = slope > 0.05 ? "IMPROVING" : slope < -0.05 ? "DECLINING" : "STABLE";
            p.riskLevel = p.predictedPct >= 75 ? "ON_TRACK" : p.predictedPct >= 60 ? "AT_RISK" : "CRITICAL";

            if (p.currentPct < 75) {
                int needed = 0, tp = present, tt = total;
                while (tt > 0 && (tp * 100 / tt) < 75 && needed < 100) { tp++; tt++; needed++; }
                p.classesNeeded = needed;
            }

            predictions.add(p);
        }

        predictions.sort(Comparator.comparingInt(p ->
            "CRITICAL".equals(p.riskLevel) ? 0 : "AT_RISK".equals(p.riskLevel) ? 1 : 2));
        return predictions;
    }

    private double computeSlope(List<Attendance> records) {
        int n = records.size();
        if (n < 2) return 0;
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        for (int i = 0; i < n; i++) {
            String status = records.get(i).getFinalStatus() != null
                ? records.get(i).getFinalStatus() : records.get(i).getStatus();
            double y = "PRESENT".equals(status) ? 1.0 : 0.0;
            sumX += i; sumY += y; sumXY += i * y; sumX2 += i * (double) i;
        }
        double denom = n * sumX2 - sumX * sumX;
        return denom == 0 ? 0 : (n * sumXY - sumX * sumY) / denom;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SESSION EXPORT
    // ══════════════════════════════════════════════════════════════════════

    public List<SessionExportRow> getSessionExport(Long sessionId) {
        List<Attendance> records = attendanceRepo.findBySessionIdOrderByStudentName(sessionId);
        List<SessionExportRow> rows = new ArrayList<>();
        for (Attendance a : records) {
            SessionExportRow row = new SessionExportRow();
            row.setStudentId(a.getStudentId());
            row.setStudentName(a.getStudentName());
            row.setBatch(a.getBatch());
            row.setFinalStatus(a.getFinalStatus());
            row.setTrustScore(a.getTrustScore());
            row.setInsideGeofence(a.isInsideGeofence());
            row.setLateSubmission(a.isLateSubmission());
            row.setIpMismatch(a.isIpMismatch());
            row.setOverriddenBy(a.getOverriddenBy());
            row.setOverrideReason(a.getOverrideReason());
            rows.add(row);
        }
        return rows;
    }

    // ══════════════════════════════════════════════════════════════════════
    // EXCEL EXPORT
    // ══════════════════════════════════════════════════════════════════════

    public byte[] exportToExcel() throws IOException {
        List<Attendance> records = attendanceRepo.findAll();

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Attendance");

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFillForegroundColor(IndexedColors.TEAL.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);

            CellStyle evenStyle = workbook.createCellStyle();
            evenStyle.setFillForegroundColor(IndexedColors.LIGHT_TURQUOISE.getIndex());
            evenStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] headers = {
                "ID", "Student Name", "Student ID", "Batch",
                "Subject", "Classroom", "Date", "Status",
                "Final Status", "Trust Score", "Trust Level", "Trust Explanation",
                "Network Type", "On WiFi", "Mesh Peers", "Verified",
                "Heartbeat Done", "Finalized At",
                "Liveness Verified", "Fraud Score", "Fraud Flags", "Fraud Flagged",
                "Score Manipulated"
            };

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 5000);
            }

            int rowIdx = 1;
            for (Attendance a : records) {
                Row row = sheet.createRow(rowIdx);
                if (rowIdx % 2 == 0) {
                    for (int c = 0; c < headers.length; c++) row.createCell(c).setCellStyle(evenStyle);
                }
                setCell(row,  0, a.getId()               != null ? a.getId().toString()        : "");
                setCell(row,  1, a.getStudentName()      != null ? a.getStudentName()          : "");
                setCell(row,  2, a.getStudentId()        != null ? a.getStudentId().toString() : "");
                setCell(row,  3, a.getBatch()            != null ? a.getBatch()                : "");
                setCell(row,  4, a.getSubject()          != null ? a.getSubject()              : "");
                setCell(row,  5, a.getClassroom()        != null ? a.getClassroom()            : "");
                setCell(row,  6, a.getDate()             != null ? a.getDate().toString()      : "");
                setCell(row,  7, a.getStatus()           != null ? a.getStatus()               : "");
                setCell(row,  8, a.getFinalStatus()      != null ? a.getFinalStatus()          : "");
                setCell(row,  9, String.valueOf(a.getTrustScore()));
                setCell(row, 10, a.getTrustLevel()       != null ? a.getTrustLevel()           : "");
                setCell(row, 11, a.getTrustExplanation() != null ? a.getTrustExplanation()     : "");
                setCell(row, 12, a.getNetworkType()      != null ? a.getNetworkType()          : "");
                setCell(row, 13, a.isOnWifi()                ? "Yes" : "No");
                setCell(row, 14, String.valueOf(a.getMeshPeers()));
                setCell(row, 15, a.isVerified()              ? "Yes" : "No");
                setCell(row, 16, a.isHeartbeatCompleted()    ? "Yes" : "No");
                setCell(row, 17, a.getFinalizedAt()      != null ? a.getFinalizedAt().toString() : "");
                setCell(row, 18, a.isLivenessVerified()      ? "Yes" : "No");
                setCell(row, 19, String.valueOf(a.getFraudScore()));
                setCell(row, 20, a.getFraudFlags()       != null ? a.getFraudFlags()           : "");
                setCell(row, 21, a.isFlaggedForFraud()       ? "Yes" : "No");
                setCell(row, 22, a.isScoreManipulated()      ? "Yes" : "No");
                rowIdx++;
            }

            for (int i = 0; i < 4; i++) sheet.autoSizeColumn(i);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════════════════

    private String extractSubnet(String ip) {
        if (ip == null) return "";
        if ("127.0.0.1".equals(ip) || "::1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip)) return "127.0.0";
        String[] parts = ip.split("\\.");
        return parts.length == 4 ? parts[0] + "." + parts[1] + "." + parts[2] : ip;
    }

    private void setCell(Row row, int col, String value) {
        Cell cell = row.getCell(col);
        if (cell == null) cell = row.createCell(col);
        cell.setCellValue(value != null ? value : "");
    }

    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}