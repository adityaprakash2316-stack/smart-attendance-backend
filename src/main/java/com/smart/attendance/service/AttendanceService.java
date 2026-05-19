package com.smart.attendance.service;

import com.smart.attendance.dto.OverrideRequest;
import com.smart.attendance.dto.SessionExportRow;
import com.smart.attendance.dto.SubjectAttendanceSummary;
import com.smart.attendance.model.Attendance;
import com.smart.attendance.model.Session;
import com.smart.attendance.model.Student;
import com.smart.attendance.repository.AttendanceRepository;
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

    private static final int TIME_WINDOW_MINUTES = 5;
    private static final int PASS_THRESHOLD      = 75;
    private static final int FLAG_THRESHOLD      = 50;
    private static final int FRAUD_FLAG_THRESHOLD = 40; // fraudScore >= this → flaggedForFraud

    private final AttendanceRepository attendanceRepo;
    private final SessionRepository    sessionRepo;
    private final StudentRepository    studentRepo;

    public AttendanceService(AttendanceRepository attendanceRepo,
                             SessionRepository    sessionRepo,
                             StudentRepository    studentRepo) {
        this.attendanceRepo = attendanceRepo;
        this.sessionRepo    = sessionRepo;
        this.studentRepo    = studentRepo;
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
    // CHECK-IN  —  now includes fraud analysis + liveness flag
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    public Attendance checkIn(Attendance attendance, String studentIp) {

        Long sessionId = attendance.getSessionId();

        // ── Guard 1: session must exist and still be active ───────────────
        Session session = sessionRepo.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found: " + sessionId));

        if (!session.isActive()) {
            throw new IllegalStateException("Session has already ended.");
        }

        // ── Guard 2: no duplicate check-in ────────────────────────────────
        if (attendanceRepo.findBySessionIdAndStudentId(sessionId, attendance.getStudentId()).isPresent()) {
            throw new IllegalStateException("You have already checked in for this session.");
        }

        // ── Stamp submission time & IP ────────────────────────────────────
        LocalDateTime now = LocalDateTime.now();
        attendance.setSubmittedAt(now);
        attendance.setStudentIp(studentIp);
        attendance.setHeartbeatCompleted(false);

        // ── Anti-proxy: time-window check ─────────────────────────────────
        if (session.getStartTime() != null) {
            LocalDateTime deadline = session.getStartTime().plusMinutes(TIME_WINDOW_MINUTES);
            if (now.isAfter(deadline)) {
                attendance.setLateSubmission(true);
                log.warn("Late submission — student {} in session {}",
                        attendance.getStudentId(), sessionId);
            }
        }

        // ── Anti-proxy: IP subnet check ───────────────────────────────────
        String teacherIp = session.getTeacherIp();
        if (teacherIp != null && studentIp != null) {
            String teacherSubnet = extractSubnet(teacherIp);
            String studentSubnet = extractSubnet(studentIp);
            if (!teacherSubnet.equals(studentSubnet)) {
                attendance.setIpMismatch(true);
                log.warn("IP mismatch — student {}: teacher={}, student={}",
                        attendance.getStudentId(), teacherSubnet, studentSubnet);
            }
        }

        // ── Apply trust-score thresholds ──────────────────────────────────
        int score = attendance.getTrustScore();

        if (score >= PASS_THRESHOLD) {
            attendance.setStatus("TEMP_PRESENT");
            attendance.setFinalStatus("TEMP_PRESENT");
            log.info("Check-in TEMP_PRESENT (score={}) — student {} in session {}",
                    score, attendance.getStudentId(), sessionId);

        } else if (score >= FLAG_THRESHOLD) {
            attendance.setStatus("TEMP_PRESENT");
            attendance.setFinalStatus("FLAGGED");
            log.warn("Check-in FLAGGED (score={}) — student {} in session {}",
                    score, attendance.getStudentId(), sessionId);

        } else {
            attendance.setStatus("ABSENT");
            attendance.setFinalStatus("ABSENT");
            log.warn("Check-in REJECTED (score={}) — student {} in session {}",
                    score, attendance.getStudentId(), sessionId);
        }

        // ── Fraud analysis (NEW) ──────────────────────────────────────────
        // Run after status is set so fraud engine can see the full picture.
        // Only analyze non-rejected check-ins (no point flagging an ABSENT).
        if (!"ABSENT".equals(attendance.getFinalStatus())) {
            runFraudAnalysis(attendance, session, studentIp);
        }

        // ── Liveness check enforcement (NEW) ─────────────────────────────
        // If liveness was NOT passed on the frontend, bump the fraud score.
        if (!Boolean.TRUE.equals(attendance.isLivenessVerified())) {
            int current = attendance.getFraudScore() != null ? attendance.getFraudScore() : 0;
            attendance.setFraudScore(current + 20);
            String existing = attendance.getFraudFlags();
            String noLiveness = "NO_LIVENESS_CHECK";
            attendance.setFraudFlags(
                existing != null && !existing.isBlank()
                    ? existing + "," + noLiveness
                    : noLiveness
            );
            log.warn("Liveness not verified — student {} in session {}",
                    attendance.getStudentId(), sessionId);
        }

        // Re-evaluate flaggedForFraud after liveness penalty
        attendance.setFlaggedForFraud(
            attendance.getFraudScore() != null && attendance.getFraudScore() >= FRAUD_FLAG_THRESHOLD
        );

        return attendanceRepo.save(attendance);
    }

    // ── Fraud analysis (extracted for clarity) ────────────────────────────

    private void runFraudAnalysis(Attendance a, Session session, String studentIp) {
        int    fraudScore = 0;
        List<String> flags = new ArrayList<>();

        // 1. Impossible travel
        List<Attendance> recentHistory = attendanceRepo
            .findByStudentIdOrderByCheckedInAtDesc(a.getStudentId());

        if (!recentHistory.isEmpty()) {
            Attendance last = recentHistory.get(0);
            if (last.getLatitude() != null && last.getSubmittedAt() != null
                    && a.getLatitude() != null) {
                long minutesApart = ChronoUnit.MINUTES.between(
                    last.getSubmittedAt(), LocalDateTime.now());
                if (minutesApart <= 10) {
                    double dist = haversineKm(
                        last.getLatitude(), last.getLongitude(),
                        a.getLatitude(),    a.getLongitude());
                    if (dist > 1.0) {
                        fraudScore += 35;
                        flags.add("IMPOSSIBLE_TRAVEL:" + String.format("%.2f", dist) + "km_in_" + minutesApart + "min");
                    }
                }
            }
        }

        // 2. GPS duplicate — exact coordinates match another student same session
        if (a.getLatitude() != null && a.getSessionId() != null) {
            List<Attendance> sameSession = attendanceRepo.findBySessionId(a.getSessionId());
            boolean exactGpsMatch = sameSession.stream()
                .filter(x -> !Objects.equals(x.getStudentId(), a.getStudentId()))
                .anyMatch(x ->
                    x.getLatitude()  != null &&
                    x.getLongitude() != null &&
                    Math.abs(x.getLatitude()  - a.getLatitude())  < 0.000001 &&
                    Math.abs(x.getLongitude() - a.getLongitude()) < 0.000001
                );
            if (exactGpsMatch) {
                fraudScore += 40;
                flags.add("GPS_DUPLICATE");
            }

            // 3. Shared network — 3+ students same session same network type
            long sameNetCount = sameSession.stream()
                .filter(x -> !Objects.equals(x.getStudentId(), a.getStudentId()))
                .filter(x -> x.getNetworkType() != null
                          && x.getNetworkType().equals(a.getNetworkType()))
                .count();
            if (sameNetCount >= 3) {
                fraudScore += 20;
                flags.add("SHARED_NETWORK:" + sameNetCount + "_others");
            }
        }

        // 4. Trust score spike vs student's own history
        if (!recentHistory.isEmpty()) {
            double avgTrust = recentHistory.stream()
                .limit(5)
                .mapToInt(Attendance::getTrustScore)
                .average()
                .orElse(0);
            if (a.getTrustScore() > avgTrust + 30 && avgTrust > 0) {
                fraudScore += 25;
                flags.add("TRUST_SPIKE:score_" + a.getTrustScore() + "_vs_avg_" + (int) avgTrust);
            }
        }

        // 5. Late submission penalty
        if (Boolean.TRUE.equals(a.isLateSubmission())) {
            fraudScore += 10;
            flags.add("LATE_SUBMISSION");
        }

        // 6. IP mismatch penalty
        if (Boolean.TRUE.equals(a.isIpMismatch())) {
            fraudScore += 15;
            flags.add("IP_MISMATCH");
        }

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

        String currentFinal = record.getFinalStatus();

        if ("PRESENT".equalsIgnoreCase(currentFinal)) {
            log.info("Finalize called on already-PRESENT record {} — no-op", id);
            return record;
        }

        if ("ABSENT".equalsIgnoreCase(currentFinal)) {
            throw new IllegalStateException(
                "Cannot finalize an ABSENT record. Student was rejected at check-in.");
        }

        record.setFinalStatus("PRESENT");
        record.setHeartbeatCompleted(true);
        record.setFinalizedAt(LocalDateTime.now());

        Attendance saved = attendanceRepo.save(record);
        log.info("Finalized attendance {} — upgraded from {} to PRESENT (student={})",
                id, currentFinal, record.getStudentId());
        return saved;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SMART UPSERT SAVE
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    @NonNull
    public Attendance save(@NonNull Attendance incoming) {
        if (incoming.getStudentId() != null && incoming.getSessionId() != null) {
            Optional<Attendance> existing =
                    attendanceRepo.findBySessionIdAndStudentId(
                            incoming.getSessionId(), incoming.getStudentId());

            if (existing.isPresent()) {
                Attendance best = existing.get();
                if (incoming.getTrustScore() > best.getTrustScore()) {
                    best.setTrustScore(incoming.getTrustScore());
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

        Attendance record = attendanceRepo
                .findBySessionIdAndStudentId(sessionId, studentId)
                .orElseGet(() -> {
                    Attendance a = new Attendance();
                    a.setSessionId(sessionId);
                    a.setStudentId(studentId);
                    a.setSubject(session.getSubject());
                    a.setClassroom(session.getClassroom());
                    a.setBatch(session.getBatch());
                    a.setStatus("ABSENT");
                    a.setDate(session.getStartTime() != null
                            ? session.getStartTime().toLocalDate()
                            : LocalDate.now());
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
        return attendanceRepo.findAll()
                .stream()
                .filter(a -> a.getTrustScore() < FLAG_THRESHOLD
                          || "FLAGGED".equalsIgnoreCase(a.getFinalStatus())
                          || Boolean.TRUE.equals(a.isFlaggedForFraud()))
                .toList();
    }

    /** All records where the fraud engine fired. */
    public List<Attendance> findFraudFlagged() {
        return attendanceRepo.findByFlaggedForFraudTrue();
    }

    // ══════════════════════════════════════════════════════════════════════
    // ATTENDANCE PREDICTIONS (NEW)
    // ══════════════════════════════════════════════════════════════════════

    public static class StudentPrediction {
        public Long   studentId;
        public String studentName;
        public String batch;
        public int    currentPct;
        public int    predictedPct;
        public String riskLevel;     // "ON_TRACK" | "AT_RISK" | "CRITICAL"
        public String trend;         // "IMPROVING" | "DECLINING" | "STABLE"
        public int    classesNeeded; // consecutive present classes to reach 75%
    }

    public List<StudentPrediction> predictAll() {
        List<Student> students = studentRepo.findAll();
        List<StudentPrediction> predictions = new ArrayList<>();

        for (Student s : students) {
            List<Attendance> records = attendanceRepo
                .findByStudentIdOrderByCheckedInAtDesc(s.getId());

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

            // Linear regression on last 10 sessions
            List<Attendance> recent = records.stream().limit(10)
                .collect(Collectors.toList());
            Collections.reverse(recent);
            double slope = computeSlope(recent);

            // Estimate 20 sessions remaining
            int sessionsLeft = 20;
            double projectedPresent = present + (slope * sessionsLeft);
            double projectedTotal   = total   + sessionsLeft;
            p.predictedPct = (int) Math.min(100, Math.max(0,
                (projectedPresent / projectedTotal) * 100));

            p.trend = slope > 0.05 ? "IMPROVING" : slope < -0.05 ? "DECLINING" : "STABLE";

            if      (p.predictedPct >= 75) p.riskLevel = "ON_TRACK";
            else if (p.predictedPct >= 60) p.riskLevel = "AT_RISK";
            else                           p.riskLevel = "CRITICAL";

            // Classes needed to reach 75%
            if (p.currentPct < 75) {
                int needed = 0, tp = present, tt = total;
                while (tt > 0 && (tp * 100 / tt) < 75 && needed < 100) {
                    tp++; tt++; needed++;
                }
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
    // TEACHER — PER-SESSION EXPORT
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
    // EXCEL EXPORT  —  now includes fraud columns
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
                "Final Status", "Trust Score", "Network Type",
                "On WiFi", "Mesh Peers", "Verified",
                "Heartbeat Done", "Finalized At",
                // NEW columns
                "Liveness Verified", "Fraud Score", "Fraud Flags", "Fraud Flagged"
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
                    for (int c = 0; c < headers.length; c++) {
                        row.createCell(c).setCellStyle(evenStyle);
                    }
                }
                setCell(row, 0,  a.getId()              != null ? a.getId().toString()       : "");
                setCell(row, 1,  a.getStudentName()     != null ? a.getStudentName()          : "");
                setCell(row, 2,  a.getStudentId()       != null ? a.getStudentId().toString() : "");
                setCell(row, 3,  a.getBatch()           != null ? a.getBatch()                : "");
                setCell(row, 4,  a.getSubject()         != null ? a.getSubject()              : "");
                setCell(row, 5,  a.getClassroom()       != null ? a.getClassroom()            : "");
                setCell(row, 6,  a.getDate()            != null ? a.getDate().toString()      : "");
                setCell(row, 7,  a.getStatus()          != null ? a.getStatus()               : "");
                setCell(row, 8,  a.getFinalStatus()     != null ? a.getFinalStatus()          : "");
                setCell(row, 9,  String.valueOf(a.getTrustScore()));
                setCell(row, 10, a.getNetworkType()     != null ? a.getNetworkType()          : "");
                setCell(row, 11, a.isOnWifi()               ? "Yes" : "No");
                setCell(row, 12, String.valueOf(a.getMeshPeers()));
                setCell(row, 13, a.isVerified()             ? "Yes" : "No");
                setCell(row, 14, a.isHeartbeatCompleted()   ? "Yes" : "No");
                setCell(row, 15, a.getFinalizedAt()     != null ? a.getFinalizedAt().toString() : "");
                // NEW columns
                setCell(row, 16, a.isLivenessVerified()     ? "Yes" : "No");
                setCell(row, 17, String.valueOf(a.getFraudScore()));
                setCell(row, 18, a.getFraudFlags()      != null ? a.getFraudFlags()           : "");
                setCell(row, 19, a.isFlaggedForFraud()      ? "Yes" : "No");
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
        if ("127.0.0.1".equals(ip) || "::1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip))
            return "127.0.0";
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