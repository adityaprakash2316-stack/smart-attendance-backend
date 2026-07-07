package com.smart.attendance.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Represents one "Verify Presence" check triggered by a teacher.
 *
 * Lifecycle:
 *   ACTIVE  → created, students are being notified and can respond
 *   CLOSED  → timeout elapsed or teacher manually closed it
 *
 * One session belongs to one attendance session (class lecture).
 * Only students in that session's batch receive the verification request.
 */
@Entity
@Table(name = "verification_sessions")
public class VerificationSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The attendance session this verification belongs to */
    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    /** Teacher who triggered this verification */
    @Column(name = "teacher_id", nullable = false)
    private Long teacherId;

    /** Batch/class this check targets (e.g. "CE-A") */
    @Column(nullable = false)
    private String batch;

    /** Subject name, for display purposes */
    @Column
    private String subject;

    /** How long students have to respond, in seconds (default 60) */
    @Column(name = "timeout_seconds", nullable = false)
    private int timeoutSeconds = 60;

    /** When this verification was created */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** When this verification expires / was closed */
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    /** ACTIVE | CLOSED */
    @Column(nullable = false)
    private String status = "ACTIVE";

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.expiresAt = this.createdAt.plusSeconds(this.timeoutSeconds);
    }

    // ── Getters & Setters ─────────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public Long getTeacherId() { return teacherId; }
    public void setTeacherId(Long teacherId) { this.teacherId = teacherId; }

    public String getBatch() { return batch; }
    public void setBatch(String batch) { this.batch = batch; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}