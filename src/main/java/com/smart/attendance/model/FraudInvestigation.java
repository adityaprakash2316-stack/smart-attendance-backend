package com.smart.attendance.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Stores the result of an AI Fraud Investigation Agent run for a single
 * flagged attendance record.
 *
 * The agent (FraudInvestigationService) gathers evidence from across the
 * system — trust score breakdown, behavioral history, mesh/WiFi peer
 * correlation with other students in the same session, and audit trail —
 * and asks an LLM to produce a verdict grounded in that evidence, rather
 * than just surfacing raw rule-based flags to the teacher/admin.
 */
@Entity
@Table(name = "fraud_investigations")
public class FraudInvestigation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attendance_id", unique = true, nullable = false)
    private Long attendanceId;

    @Column(name = "student_id")
    private Long studentId;

    @Column(name = "student_name")
    private String studentName;

    @Column(name = "session_id")
    private Long sessionId;

    /** CLEAR | LOW_CONCERN | SUSPICIOUS | HIGH_RISK */
    @Column(name = "risk_verdict")
    private String riskVerdict;

    /** 0-100, how confident the model is in its verdict */
    @Column(name = "confidence")
    private Integer confidence;

    @Column(name = "reasoning", columnDefinition = "TEXT")
    private String reasoning;

    @Column(name = "recommended_action", columnDefinition = "TEXT")
    private String recommendedAction;

    /** Short evidence phrases, stored as a "||"-joined string */
    @Column(name = "key_evidence", columnDefinition = "TEXT")
    private String keyEvidence;

    @Column(name = "model_used")
    private String modelUsed;

    @Column(name = "investigated_at")
    private LocalDateTime investigatedAt;

    @PrePersist
    @PreUpdate
    protected void stamp() {
        this.investigatedAt = LocalDateTime.now();
    }

    // ── Getters & Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAttendanceId() { return attendanceId; }
    public void setAttendanceId(Long attendanceId) { this.attendanceId = attendanceId; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public String getRiskVerdict() { return riskVerdict; }
    public void setRiskVerdict(String riskVerdict) { this.riskVerdict = riskVerdict; }

    public Integer getConfidence() { return confidence != null ? confidence : 0; }
    public void setConfidence(Integer confidence) { this.confidence = confidence; }

    public String getReasoning() { return reasoning; }
    public void setReasoning(String reasoning) { this.reasoning = reasoning; }

    public String getRecommendedAction() { return recommendedAction; }
    public void setRecommendedAction(String recommendedAction) { this.recommendedAction = recommendedAction; }

    public String getKeyEvidence() { return keyEvidence; }
    public void setKeyEvidence(String keyEvidence) { this.keyEvidence = keyEvidence; }

    public String getModelUsed() { return modelUsed; }
    public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }

    public LocalDateTime getInvestigatedAt() { return investigatedAt; }
    public void setInvestigatedAt(LocalDateTime investigatedAt) { this.investigatedAt = investigatedAt; }
}