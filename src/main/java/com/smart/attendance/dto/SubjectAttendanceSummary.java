package com.smart.attendance.dto;

/**
 * Represents a student's attendance summary for a single subject.
 * Returned by GET /attendance/student/{studentId}/subject-summary
 */
public class SubjectAttendanceSummary {

    private String subject;
    private long totalSessions;   // total sessions held for this subject
    private long presentCount;    // sessions student was PRESENT (finalStatus)
    private double percentage;    // (presentCount / totalSessions) * 100

    public SubjectAttendanceSummary() {}

    public SubjectAttendanceSummary(String subject, long totalSessions, long presentCount) {
        this.subject = subject;
        this.totalSessions = totalSessions;
        this.presentCount = presentCount;
        this.percentage = totalSessions == 0 ? 0.0
                : Math.round((presentCount * 100.0 / totalSessions) * 10.0) / 10.0;
    }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public long getTotalSessions() { return totalSessions; }
    public void setTotalSessions(long totalSessions) { this.totalSessions = totalSessions; }

    public long getPresentCount() { return presentCount; }
    public void setPresentCount(long presentCount) { this.presentCount = presentCount; }

    public double getPercentage() { return percentage; }
    public void setPercentage(double percentage) { this.percentage = percentage; }
}