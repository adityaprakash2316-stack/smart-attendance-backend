package com.smart.attendance.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Records one student's response to a VerificationSession.
 *
 * Status values:
 *   VERIFIED   → face matched successfully
 *   FAILED     → face did not match
 *   TIMED_OUT  → student never responded before session closed
 *
 * One VerificationSession has many VerificationResponses (one per student).
 */
@Entity
@Table(
    name = "verification_responses",
    uniqueConstraints = @UniqueConstraint(
        columnNames = {"verification_session_id", "student_id"},
        name = "uq_verification_response_per_student"
    )
)
public class VerificationResponse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Which verification session this response belongs to */
    @Column(name = "verification_session_id", nullable = false)
    private Long verificationSessionId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "student_name")
    private String studentName;

    /**
     * VERIFIED | FAILED | TIMED_OUT
     * Populated after face validation or when session expires.
     */
    @Column(nullable = false)
    private String status;

    /** Cosine/Euclidean distance score from face comparison (lower = closer match) */
    @Column(name = "face_score")
    private Double faceScore;

    /** When the student submitted their response (null if TIMED_OUT) */
    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    // ── Getters & Setters ─────────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getVerificationSessionId() { return verificationSessionId; }
    public void setVerificationSessionId(Long verificationSessionId) {
        this.verificationSessionId = verificationSessionId;
    }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Double getFaceScore() { return faceScore; }
    public void setFaceScore(Double faceScore) { this.faceScore = faceScore; }

    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
}