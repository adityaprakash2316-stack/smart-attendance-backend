package com.smart.attendance.service;

import com.smart.attendance.model.*;
import com.smart.attendance.repository.*;
import com.smart.attendance.websocket.VerificationWebSocketHandler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class VerificationService {

    private final VerificationSessionRepository  sessionRepo;
    private final VerificationResponseRepository responseRepo;
    private final StudentRepository              studentRepo;
    private final AttendanceRepository           attendanceRepo;
    private final VerificationWebSocketHandler   wsHandler;
    private final StudentService                 studentService;

    public VerificationService(
            VerificationSessionRepository sessionRepo,
            VerificationResponseRepository responseRepo,
            StudentRepository studentRepo,
            AttendanceRepository attendanceRepo,
            VerificationWebSocketHandler wsHandler,
            StudentService studentService) {
        this.sessionRepo    = sessionRepo;
        this.responseRepo   = responseRepo;
        this.studentRepo    = studentRepo;
        this.attendanceRepo = attendanceRepo;
        this.wsHandler      = wsHandler;
        this.studentService = studentService;
    }

    // ── Start verification ────────────────────────────────────────────────────

    /**
     * Teacher triggers a presence check for an active attendance session.
     * Creates a VerificationSession and broadcasts to all students in the batch.
     */
    @Transactional
    public VerificationSession startVerification(
            Long attendanceSessionId,
            Long teacherId,
            String batch,
            String subject,
            String teacherName,
            int timeoutSeconds) {

        // Only one active verification per attendance session at a time
        sessionRepo.findBySessionIdAndStatus(attendanceSessionId, "ACTIVE")
                .ifPresent(existing -> {
                    throw new IllegalStateException(
                            "A verification is already active for this session.");
                });

        VerificationSession vs = new VerificationSession();
        vs.setSessionId(attendanceSessionId);
        vs.setTeacherId(teacherId);
        vs.setBatch(batch);
        vs.setSubject(subject);
        vs.setTimeoutSeconds(timeoutSeconds);
        vs.setStatus("ACTIVE");
        VerificationSession saved = sessionRepo.save(vs);

        // Broadcast START to all students in the batch via WebSocket
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type",                   "VERIFICATION_START");
        payload.put("verificationSessionId",  saved.getId());
        payload.put("timeoutSeconds",         timeoutSeconds);
        payload.put("subject",                subject);
        payload.put("teacherName",            teacherName);
        payload.put("expiresAt",              saved.getExpiresAt().toString());
        wsHandler.notifyStudents(batch, payload);

        return saved;
    }

    // ── Student submits face ──────────────────────────────────────────────────

    /**
     * Student submits their face embedding for verification.
     * Reuses the existing face-comparison logic from StudentService.
     * Broadcasts the result to the teacher immediately.
     */
    @Transactional
    public VerificationResponse submitResponse(
            Long verificationSessionId,
            Long studentId,
            String faceEmbeddingJson) {

        VerificationSession vs = sessionRepo.findById(verificationSessionId)
                .orElseThrow(() -> new IllegalArgumentException("Verification session not found"));

        if (!"ACTIVE".equals(vs.getStatus())) {
            throw new IllegalStateException("Verification session is no longer active");
        }
        if (LocalDateTime.now().isAfter(vs.getExpiresAt())) {
            throw new IllegalStateException("Verification session has expired");
        }

        // Prevent duplicate submissions
        responseRepo.findByVerificationSessionIdAndStudentId(verificationSessionId, studentId)
                .ifPresent(r -> {
                    throw new IllegalStateException("You have already submitted verification");
                });

        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Student not found"));

        // Reuse existing face verification logic from StudentService
        boolean matched = false;
        try {
            matched = studentService.verifyFace(studentId, faceEmbeddingJson);
        } catch (Exception ignored) {
            // Face not registered or comparison failed → treat as FAILED
        }

        VerificationResponse response = new VerificationResponse();
        response.setVerificationSessionId(verificationSessionId);
        response.setStudentId(studentId);
        response.setStudentName(student.getName());
        response.setStatus(matched ? "VERIFIED" : "FAILED");
        response.setRespondedAt(LocalDateTime.now());
        VerificationResponse saved = responseRepo.save(response);

        // ✅ FIX: use long to match repository return type
        long verifiedCount = responseRepo.countByVerificationSessionIdAndStatus(
                verificationSessionId, "VERIFIED");
        long totalCount = attendanceRepo.countBySessionId(vs.getSessionId());

        // Push live update to teacher
        Map<String, Object> update = new LinkedHashMap<>();
        update.put("type",                  "VERIFICATION_UPDATE");
        update.put("verificationSessionId", verificationSessionId);
        update.put("studentId",             studentId);
        update.put("studentName",           student.getName());
        update.put("status",                saved.getStatus());
        update.put("verifiedCount",         (int) verifiedCount); // safe cast — won't exceed int range
        update.put("totalCount",            (int) totalCount);
        wsHandler.notifyTeacher(String.valueOf(vs.getTeacherId()), update);

        return saved;
    }

    // ── Auto-close expired sessions ───────────────────────────────────────────

    /**
     * Runs every 5 seconds to close any sessions whose timeout has elapsed.
     * Marks all non-responding students as TIMED_OUT and broadcasts closure.
     */
    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void closeExpiredSessions() {
        List<VerificationSession> expired =
                sessionRepo.findExpiredActiveSessions(LocalDateTime.now());

        for (VerificationSession vs : expired) {
            closeSession(vs);
        }
    }

    /**
     * Teacher manually closes a verification session early.
     */
    @Transactional
    public void closeSessionManually(Long verificationSessionId, Long teacherId) {
        VerificationSession vs = sessionRepo.findById(verificationSessionId)
                .orElseThrow(() -> new IllegalArgumentException("Verification session not found"));
        if (!vs.getTeacherId().equals(teacherId)) {
            throw new IllegalStateException("Not authorized to close this session");
        }
        if ("CLOSED".equals(vs.getStatus())) return;
        closeSession(vs);
    }

    private void closeSession(VerificationSession vs) {
        vs.setStatus("CLOSED");
        sessionRepo.save(vs);

        // ✅ FIX: uses findStudentIdsBySessionId — now added to AttendanceRepository
        List<Long> presentStudentIds = attendanceRepo.findStudentIdsBySessionId(vs.getSessionId());
        List<VerificationResponse> existing = responseRepo.findByVerificationSessionId(vs.getId());
        Set<Long> respondedIds = new HashSet<>();
        for (VerificationResponse r : existing) respondedIds.add(r.getStudentId());

        // Mark every student who didn't respond as TIMED_OUT
        for (Long studentId : presentStudentIds) {
            if (!respondedIds.contains(studentId)) {
                Student student = studentRepo.findById(studentId).orElse(null);
                VerificationResponse timeout = new VerificationResponse();
                timeout.setVerificationSessionId(vs.getId());
                timeout.setStudentId(studentId);
                timeout.setStudentName(student != null ? student.getName() : "Unknown");
                timeout.setStatus("TIMED_OUT");
                responseRepo.save(timeout);
            }
        }

        // Build summary counts
        long verified = responseRepo.countByVerificationSessionIdAndStatus(vs.getId(), "VERIFIED");
        long failed   = responseRepo.countByVerificationSessionIdAndStatus(vs.getId(), "FAILED");
        long timedOut = responseRepo.countByVerificationSessionIdAndStatus(vs.getId(), "TIMED_OUT");

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("verified",  (int) verified);
        summary.put("failed",    (int) failed);
        summary.put("timedOut",  (int) timedOut);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type",                  "VERIFICATION_CLOSED");
        payload.put("verificationSessionId", vs.getId());
        payload.put("summary",               summary);

        wsHandler.notifySessionClosed(
                String.valueOf(vs.getTeacherId()), vs.getBatch(), payload);
    }

    // ── Queries ───────────────────────────────────────────────────────────────

    public List<VerificationResponse> getResponses(Long verificationSessionId) {
        return responseRepo.findByVerificationSessionId(verificationSessionId);
    }

    public Optional<VerificationSession> getActiveSession(Long attendanceSessionId) {
        return sessionRepo.findBySessionIdAndStatus(attendanceSessionId, "ACTIVE");
    }
}