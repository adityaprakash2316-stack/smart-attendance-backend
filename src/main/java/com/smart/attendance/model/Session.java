package com.smart.attendance.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "sessions")
public class Session {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String teacherId;
    private String teacherIp;
    private String subject;
    private String classroom;
    private String batch;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "session_duration")
    private String sessionDuration;

    @Column(name = "radius_meters", nullable = false)
    private Double radiusMeters = 100.0;

    private Double latitude;
    private Double longitude;

    private Boolean wifiLocked;
    private String  wifiName;
    private String  wifiBssid;

    private Integer totalStudents;
    private Integer totalPresent;

    // 'active' defaults to true — kept as Boolean wrapper but defaulted here
    // so existing rows without a DB default don't crash on load
    private Boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        // Ensure safe defaults on first persist if caller didn't set them
        if (this.active        == null) this.active        = true;
        if (this.radiusMeters  == null) this.radiusMeters  = 100.0;
        if (this.totalStudents == null) this.totalStudents = 0;
        if (this.totalPresent  == null) this.totalPresent  = 0;
        if (this.wifiLocked    == null) this.wifiLocked    = false;
        if (this.latitude      == null) this.latitude      = 0.0;
        if (this.longitude     == null) this.longitude     = 0.0;
    }

    // ── GETTERS & SETTERS ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }

    public String getTeacherIp() { return teacherIp; }
    public void setTeacherIp(String teacherIp) { this.teacherIp = teacherIp; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getClassroom() { return classroom; }
    public void setClassroom(String classroom) { this.classroom = classroom; }

    public String getBatch() { return batch; }
    public void setBatch(String batch) { this.batch = batch; }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }

    public String getSessionDuration() { return sessionDuration; }
    public void setSessionDuration(String sessionDuration) { this.sessionDuration = sessionDuration; }

    public double getRadiusMeters() { return radiusMeters != null ? radiusMeters : 100.0; }
    public void setRadiusMeters(double radiusMeters) { this.radiusMeters = radiusMeters; }

    public double getLatitude() { return latitude != null ? latitude : 0.0; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude != null ? longitude : 0.0; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public boolean isWifiLocked() { return Boolean.TRUE.equals(wifiLocked); }
    public void setWifiLocked(boolean wifiLocked) { this.wifiLocked = wifiLocked; }

    public String getWifiName() { return wifiName; }
    public void setWifiName(String wifiName) { this.wifiName = wifiName; }

    public String getWifiBssid() { return wifiBssid; }
    public void setWifiBssid(String wifiBssid) { this.wifiBssid = wifiBssid; }

    public int getTotalStudents() { return totalStudents != null ? totalStudents : 0; }
    public void setTotalStudents(int totalStudents) { this.totalStudents = totalStudents; }

    public int getTotalPresent() { return totalPresent != null ? totalPresent : 0; }
    public void setTotalPresent(int totalPresent) { this.totalPresent = totalPresent; }

    public boolean isActive() { return Boolean.TRUE.equals(active); }
    public void setActive(boolean active) { this.active = active; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}