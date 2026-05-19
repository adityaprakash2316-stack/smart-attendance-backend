package com.smart.attendance.dto;

/**
 * Request body for teacher's manual attendance override.
 * POST /sessions/{sessionId}/attendance/{studentId}/override
 */
public class OverrideRequest {

    private String status;   // "PRESENT" or "ABSENT"
    private String reason;   // optional reason text
    private String teacherId;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }
}