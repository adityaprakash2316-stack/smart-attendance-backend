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

    @Column(name = "trust_level")
    private String trustLevel;

    @Column(name = "trust_explanation", columnDefinition = "TEXT")
    private String trustExplanation;

    private Double  latitude;
    private Double  longitude;

    // FIX: added explicit @Column names for WiFi/network fields.
    // Without @Column, Hibernate uses the camelCase field name as-is for the
    // column name — which works in most configs, but Spring Boot's default
    // naming strategy (SpringPhysicalNamingStrategy) converts camelCase to
    // snake_case automatically. Adding @Column makes it explicit and safe
    // across all naming strategy configs (default, legacy, or custom).

    @Column(name = "network_type")
    private String networkType;

    @Column(name = "mesh_peers")
    private Integer meshPeers;

    @Column(name = "inside_geofence")
    private Boolean insideGeofence;

    @Column(name = "session_duration")
    private Integer sessionDuration;

    private Boolean verified;

    @Column(name = "wifi_peers")
    private Integer wifiPeers;

    @Column(name = "on_wifi")
    private Boolean onWifi;

    @Column(name = "average_rssi")
    private Integer averageRssi;

    // ── Anti-proxy fields ──────────────────────────────────────────────────

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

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

    @Column(name = "fraud_score")
    private Integer fraudScore = 0;

    @Column(name = "fraud_flags", columnDefinition = "TEXT")
    private String fraudFlags;

    @Column(name = "flagged_for_fraud")
    private Boolean flaggedForFraud = false;

    // ── Liveness detection fields ──────────────────────────────────────────

    @Column(name = "liveness_verified")
    private Boolean livenessVerified = false;

    @Column(name = "liveness_challenge")
    private String livenessChallenge;

    // ── Score tamper detection ─────────────────────────────────────────────

    @Column(name = "score_manipulated")
    private Boolean scoreManipulated = false;

    // ── Per-signal breakdown (Neural Trust Core) ───────────────────────────
    // Populated by AttendanceService.checkIn() from TrustScoreResponse.
    // Hibernate adds these columns automatically on restart (ddl-auto=update).

    @Column(name = "spatial_anchor_score")
    private Integer spatialAnchorScore;   // Geofence      max 27

    @Column(name = "network_link_score")
    private Integer networkLinkScore;     // College WiFi  max 20

    @Column(name = "signal_ghosts_score")
    private Integer signalGhostsScore;   // WiFi Peers    max 15

    @Column(name = "mesh_pulse_score")
    private Integer meshPulseScore;      // BT Mesh Peers max 15

    @Column(name = "signal_purity_score")
    private Integer signalPurityScore;   // RSSI          max 10

    @Column(name = "biometric_ghost_score")
    private Integer biometricGhostScore; // Face Liveness max  8

    @Column(name = "pattern_shadow_score")
    private Integer patternShadowScore;  // Behavioral    max  5

    // ── Lifecycle ──────────────────────────────────────────────────────────

    @PrePersist
    protected void onCreate() {
        if (this.checkedInAt == null) {
            this.checkedInAt = LocalDateTime.now();
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // GETTERS & SETTERS — original fields
    // ══════════════════════════════════════════════════════════════════════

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

    public String getTrustLevel() { return trustLevel; }
    public void setTrustLevel(String trustLevel) { this.trustLevel = trustLevel; }

    public String getTrustExplanation() { return trustExplanation; }
    public void setTrustExplanation(String trustExplanation) { this.trustExplanation = trustExplanation; }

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

    public Boolean isScoreManipulated() { return Boolean.TRUE.equals(scoreManipulated); }
    public void setScoreManipulated(Boolean scoreManipulated) { this.scoreManipulated = scoreManipulated; }

    // ══════════════════════════════════════════════════════════════════════
    // GETTERS & SETTERS — per-signal breakdown
    // ══════════════════════════════════════════════════════════════════════

    public Integer getSpatialAnchorScore() { return spatialAnchorScore != null ? spatialAnchorScore : 0; }
    public void setSpatialAnchorScore(Integer spatialAnchorScore) { this.spatialAnchorScore = spatialAnchorScore; }

    public Integer getNetworkLinkScore() { return networkLinkScore != null ? networkLinkScore : 0; }
    public void setNetworkLinkScore(Integer networkLinkScore) { this.networkLinkScore = networkLinkScore; }

    public Integer getSignalGhostsScore() { return signalGhostsScore != null ? signalGhostsScore : 0; }
    public void setSignalGhostsScore(Integer signalGhostsScore) { this.signalGhostsScore = signalGhostsScore; }

    public Integer getMeshPulseScore() { return meshPulseScore != null ? meshPulseScore : 0; }
    public void setMeshPulseScore(Integer meshPulseScore) { this.meshPulseScore = meshPulseScore; }

    public Integer getSignalPurityScore() { return signalPurityScore != null ? signalPurityScore : 0; }
    public void setSignalPurityScore(Integer signalPurityScore) { this.signalPurityScore = signalPurityScore; }

    public Integer getBiometricGhostScore() { return biometricGhostScore != null ? biometricGhostScore : 0; }
    public void setBiometricGhostScore(Integer biometricGhostScore) { this.biometricGhostScore = biometricGhostScore; }

    public Integer getPatternShadowScore() { return patternShadowScore != null ? patternShadowScore : 0; }
    public void setPatternShadowScore(Integer patternShadowScore) { this.patternShadowScore = patternShadowScore; }
}