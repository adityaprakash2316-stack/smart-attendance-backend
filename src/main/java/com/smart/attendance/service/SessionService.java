package com.smart.attendance.service;

import com.smart.attendance.model.Session;
import com.smart.attendance.repository.LocationHeartbeatRepository;
import com.smart.attendance.repository.SessionRepository;
import com.smart.attendance.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);

    private final SessionRepository           sessionRepo;
    private final StudentRepository           studentRepo;
    private final SimpMessagingTemplate       messagingTemplate;
    private final EmailService                emailService;
    private final LocationHeartbeatRepository heartbeatRepo;

    public SessionService(SessionRepository sessionRepo,
                          StudentRepository studentRepo,
                          SimpMessagingTemplate messagingTemplate,
                          EmailService emailService,
                          LocationHeartbeatRepository heartbeatRepo) {
        this.sessionRepo       = sessionRepo;
        this.studentRepo       = studentRepo;
        this.messagingTemplate = messagingTemplate;
        this.emailService      = emailService;
        this.heartbeatRepo     = heartbeatRepo;
    }

    // ══════════════════════════════════════════════════════════════════════
    // CREATE — broadcasts two WebSocket events:
    //   /topic/sessions/{batch}  → real-time alert for students in this batch
    //   /topic/notifications     → dashboard banner for all connected clients
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    public Session createSession(Session session) {
        session.setStartTime(LocalDateTime.now());
        session.setActive(true);

        // Normalise batch — consistent casing prevents query mismatches
        if (session.getBatch() != null) {
            session.setBatch(session.getBatch().toUpperCase().trim().replace(" ", ""));
        }

        Session saved = sessionRepo.save(session);

        // Push to students subscribed to their batch channel
        messagingTemplate.convertAndSend(
            "/topic/sessions/" + (saved.getBatch() != null ? saved.getBatch().replace(" ", "").trim() : "unknown"),
            Map.of(
                "type",      "SESSION_STARTED",
                "sessionId", saved.getId(),
                "subject",   saved.getSubject(),
                "classroom", saved.getClassroom(),
                "batch",     saved.getBatch(),
                "teacherId", saved.getTeacherId(),
                "startTime", saved.getStartTime().toString()
            )
        );

        // Push to dashboard notification panel
        messagingTemplate.convertAndSend(
            "/topic/notifications",
            Map.of(
                "title",   "Session Started",
                "message", saved.getSubject() + " session is now live in " + saved.getClassroom()
                         + (saved.getBatch() != null ? " · Batch " + saved.getBatch() : ""),
                "type",    "success"
            )
        );

        log.info("WebSocket: SESSION_STARTED broadcast — subject={}, batch={}, session={}",
                saved.getSubject(), saved.getBatch(), saved.getId());
        return saved;
    }

    // ══════════════════════════════════════════════════════════════════════
    // END SESSION — sets endTime + duration, broadcasts ended event,
    //               sends async summary email to teacher
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    public Session endSession(Long sessionId) {
        Session session = sessionRepo.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found: " + sessionId));

        LocalDateTime end = LocalDateTime.now();
        session.setEndTime(end);
        session.setActive(false);

        // Human-readable duration stored on the entity
        if (session.getStartTime() != null) {
            Duration dur = Duration.between(session.getStartTime(), end);
            long h = dur.toHours();
            long m = dur.toMinutesPart();
            session.setSessionDuration(h > 0 ? h + "h " + m + "m" : m + " min");
        }

        Session saved = sessionRepo.save(session);

        // Push to students — frontend locks the check-in UI
        messagingTemplate.convertAndSend(
            "/topic/sessions/" + saved.getBatch(),
            Map.of(
                "type",      "SESSION_ENDED",
                "sessionId", saved.getId(),
                "subject",   saved.getSubject()
            )
        );

        // Push to dashboard notification panel
        messagingTemplate.convertAndSend(
            "/topic/notifications",
            Map.of(
                "title",   "Session Ended",
                "message", saved.getSubject() + " session has ended"
                         + (saved.getClassroom() != null ? " in " + saved.getClassroom() : ""),
                "type",    "warning"
            )
        );

        log.info("WebSocket: SESSION_ENDED broadcast — session={}, duration={}",
                saved.getId(), saved.getSessionDuration());

        // Clean up GPS heartbeats when session ends
        heartbeatRepo.deleteBySessionId(sessionId);

        // Async summary email — does not block the HTTP response
        String teacherEmail = resolveTeacherEmail(saved.getTeacherId());
        if (teacherEmail != null) {
            emailService.sendSessionSummaryEmail(saved, teacherEmail);
        } else {
            log.warn("Could not resolve teacher email for teacherId={}", saved.getTeacherId());
        }

        return saved;
    }

    // ══════════════════════════════════════════════════════════════════════
    // QUERY HELPERS
    // ══════════════════════════════════════════════════════════════════════

    public List<Session> getActiveSessions() {
        return sessionRepo.findByActiveTrue();
    }

    public List<Session> getActiveSessionsByBatch(String batch) {
        return sessionRepo.findByBatchAndActiveTrue(batch.toUpperCase().trim());
    }

    public List<Session> getSessionsByTeacher(String teacherId) {
        return sessionRepo.findByTeacherId(teacherId);
    }

    public List<Session> getActiveSessionsByTeacher(String teacherId) {
        return sessionRepo.findByTeacherIdAndActiveTrue(teacherId);
    }

    public Optional<Session> findById(Long id) {
        return sessionRepo.findById(id);
    }

    public List<Session> findAll() {
        return sessionRepo.findAll();
    }

    public Session save(Session session) {
        return sessionRepo.save(session);
    }

    public void deleteById(Long id) {
        sessionRepo.deleteById(id);
    }

    // ══════════════════════════════════════════════════════════════════════
    // PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Resolves teacher email from the students table via teacherId (stored as Long).
     * Falls back to treating teacherId itself as an email if it contains '@'.
     * Adjust if teachers are stored in a dedicated repository.
     */
    private String resolveTeacherEmail(String teacherId) {
        if (teacherId == null) return null;
        try {
            Long id = Long.parseLong(teacherId);
            return studentRepo.findById(id).map(s -> s.getEmail()).orElse(null);
        } catch (NumberFormatException e) {
            return teacherId.contains("@") ? teacherId : null;
        }
    }
}