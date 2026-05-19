package com.smart.attendance.dto;

/**
 * One row in a per-session attendance export.
 * Returned by GET /sessions/{sessionId}/export
 */
public class SessionExportRow {

    private Long studentId;
    private String studentName;
    private String batch;
    private String finalStatus;
    private int trustScore;
    private boolean insideGeofence;
    private boolean lateSubmission;
    private boolean ipMismatch;
    private String overriddenBy;   // null if not overridden
    private String overrideReason;

    public SessionExportRow() {}

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getBatch() { return batch; }
    public void setBatch(String batch) { this.batch = batch; }

    public String getFinalStatus() { return finalStatus; }
    public void setFinalStatus(String finalStatus) { this.finalStatus = finalStatus; }

    public int getTrustScore() { return trustScore; }
    public void setTrustScore(int trustScore) { this.trustScore = trustScore; }

    public boolean isInsideGeofence() { return insideGeofence; }
    public void setInsideGeofence(boolean insideGeofence) { this.insideGeofence = insideGeofence; }

    public boolean isLateSubmission() { return lateSubmission; }
    public void setLateSubmission(boolean lateSubmission) { this.lateSubmission = lateSubmission; }

    public boolean isIpMismatch() { return ipMismatch; }
    public void setIpMismatch(boolean ipMismatch) { this.ipMismatch = ipMismatch; }

    public String getOverriddenBy() { return overriddenBy; }
    public void setOverriddenBy(String overriddenBy) { this.overriddenBy = overriddenBy; }

    public String getOverrideReason() { return overrideReason; }
    public void setOverrideReason(String overrideReason) { this.overrideReason = overrideReason; }
}