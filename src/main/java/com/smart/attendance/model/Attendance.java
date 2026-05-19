package com.smart.attendance.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "attendance")
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long   studentId;
    private String studentName;
    private String batch;
    private LocalDate date;

    private String status;
    private String finalStatus;

    private Long   sessionId;
    private String subject;
    private String classroom;

    private Integer trustScore;
    private Double  latitude;
    private Double  longitude;
    private String  networkType;
    private Integer meshPeers;
    private Boolean insideGeofence;
    private Integer sessionDuration;
    private Boolean verified;

    private Integer wifiPeers;
    private Boolean onWifi;
    private Integer averageRssi;

    // ── Anti-proxy fields ──────────────────────────────────────────────────

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /**
     * Timestamp of when the student physically submitted their check-in.
     * Auto-set on first persist via {@link #onCreate()}.
     * Used by FraudDetectionService (impossible-travel, trust-spike checks)
     * and by AttendanceRepository#findByStudentIdOrderByCheckedInAtDesc.
     */
    @Column(name = "checked_in_at")
    private LocalDateTime checkedInAt;

    @Column(name = "student_ip")
    private String studentIp;

    @Column(name = "late_submission")
    private Boolean lateSubmission;

    @Column(name = "ip_mismatch")
    private Boolean ipMismatch;

    // ── Override fields ────────────────────────────────────────────────────

    @Column(name = "overridden_by")
    private String overriddenBy;

    @Column(name = "override_reason")
    private String overrideReason;

    @Column(name = "overridden_at")
    private LocalDateTime overriddenAt;

    // ── Heartbeat / finalization fields ───────────────────────────────────

    @Column(name = "heartbeat_completed")
    private Boolean heartbeatCompleted;

    @Column(name = "finalized_at")
    private LocalDateTime finalizedAt;

    // ── Fraud detection fields ─────────────────────────────────────────────

    /** 0–100 composite fraud risk score. Higher = more suspicious. */
    @Column(name = "fraud_score")
    private Integer fraudScore = 0;

    /**
     * Comma-separated list of triggered fraud rule names.
     * e.g. "IMPOSSIBLE_TRAVEL:1.23km in 3min,GPS_DUPLICATE"
     */
    @Column(name = "fraud_flags", columnDefinition = "TEXT")
    private String fraudFlags;

    /** true when fraudScore >= 40 (threshold in FraudDetectionService). */
    @Column(name = "flagged_for_fraud")
    private Boolean flaggedForFraud = false;

    // ── Liveness detection fields ──────────────────────────────────────────

    /** Whether the anti-spoofing liveness challenge was passed on the frontend. */
    @Column(name = "liveness_verified")
    private Boolean livenessVerified = false;

    /** Which challenge the student completed: "blink", "turn_left", etc. */
    @Column(name = "liveness_challenge")
    private String livenessChallenge;

    // ── Lifecycle ──────────────────────────────────────────────────────────

    /**
     * Auto-populates checkedInAt on first insert so call sites never need
     * to set it manually.  Preserves any value already set (e.g. from a
     * backdated correction flow).
     */
    @PrePersist
    protected void onCreate() {
        if (this.checkedInAt == null) {
            this.checkedInAt = LocalDateTime.now();
        }
    }

    // ── GETTERS & SETTERS ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getBatch() { return batch; }
    public void setBatch(String batch) { this.batch = batch; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getFinalStatus() { return finalStatus; }
    public void setFinalStatus(String finalStatus) { this.finalStatus = finalStatus; }

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getClassroom() { return classroom; }
    public void setClassroom(String classroom) { this.classroom = classroom; }

    public Integer getTrustScore() { return trustScore != null ? trustScore : 0; }
    public void setTrustScore(Integer trustScore) { this.trustScore = trustScore; }

    public Double getLatitude() { return latitude != null ? latitude : 0.0; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude != null ? longitude : 0.0; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public String getNetworkType() { return networkType; }
    public void setNetworkType(String networkType) { this.networkType = networkType; }

    public Integer getMeshPeers() { return meshPeers != null ? meshPeers : 0; }
    public void setMeshPeers(Integer meshPeers) { this.meshPeers = meshPeers; }

    public Boolean isInsideGeofence() { return Boolean.TRUE.equals(insideGeofence); }
    public void setInsideGeofence(Boolean insideGeofence) { this.insideGeofence = insideGeofence; }

    public Integer getSessionDuration() { return sessionDuration != null ? sessionDuration : 0; }
    public void setSessionDuration(Integer sessionDuration) { this.sessionDuration = sessionDuration; }

    public Boolean isVerified() { return Boolean.TRUE.equals(verified); }
    public void setVerified(Boolean verified) { this.verified = verified; }

    public Integer getWifiPeers() { return wifiPeers != null ? wifiPeers : 0; }
    public void setWifiPeers(Integer wifiPeers) { this.wifiPeers = wifiPeers; }

    public Boolean isOnWifi() { return Boolean.TRUE.equals(onWifi); }
    public void setOnWifi(Boolean onWifi) { this.onWifi = onWifi; }

    public Integer getAverageRssi() { return averageRssi != null ? averageRssi : 0; }
    public void setAverageRssi(Integer averageRssi) { this.averageRssi = averageRssi; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public LocalDateTime getCheckedInAt() { return checkedInAt; }
    public void setCheckedInAt(LocalDateTime checkedInAt) { this.checkedInAt = checkedInAt; }

    public String getStudentIp() { return studentIp; }
    public void setStudentIp(String studentIp) { this.studentIp = studentIp; }

    public Boolean isLateSubmission() { return Boolean.TRUE.equals(lateSubmission); }
    public void setLateSubmission(Boolean lateSubmission) { this.lateSubmission = lateSubmission; }

    public Boolean isIpMismatch() { return Boolean.TRUE.equals(ipMismatch); }
    public void setIpMismatch(Boolean ipMismatch) { this.ipMismatch = ipMismatch; }

    public String getOverriddenBy() { return overriddenBy; }
    public void setOverriddenBy(String overriddenBy) { this.overriddenBy = overriddenBy; }

    public String getOverrideReason() { return overrideReason; }
    public void setOverrideReason(String overrideReason) { this.overrideReason = overrideReason; }

    public LocalDateTime getOverriddenAt() { return overriddenAt; }
    public void setOverriddenAt(LocalDateTime overriddenAt) { this.overriddenAt = overriddenAt; }

    public Boolean isHeartbeatCompleted() { return Boolean.TRUE.equals(heartbeatCompleted); }
    public void setHeartbeatCompleted(Boolean heartbeatCompleted) { this.heartbeatCompleted = heartbeatCompleted; }

    public LocalDateTime getFinalizedAt() { return finalizedAt; }
    public void setFinalizedAt(LocalDateTime finalizedAt) { this.finalizedAt = finalizedAt; }

    public Integer getFraudScore() { return fraudScore != null ? fraudScore : 0; }
    public void setFraudScore(Integer fraudScore) { this.fraudScore = fraudScore; }

    public String getFraudFlags() { return fraudFlags; }
    public void setFraudFlags(String fraudFlags) { this.fraudFlags = fraudFlags; }

    public Boolean isFlaggedForFraud() { return Boolean.TRUE.equals(flaggedForFraud); }
    public void setFlaggedForFraud(Boolean flaggedForFraud) { this.flaggedForFraud = flaggedForFraud; }

    public Boolean isLivenessVerified() { return Boolean.TRUE.equals(livenessVerified); }
    public void setLivenessVerified(Boolean livenessVerified) { this.livenessVerified = livenessVerified; }

    public String getLivenessChallenge() { return livenessChallenge; }
    public void setLivenessChallenge(String livenessChallenge) { this.livenessChallenge = livenessChallenge; }
}