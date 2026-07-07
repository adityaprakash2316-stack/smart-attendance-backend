// src/main/java/com/smart/attendance/model/LocationHeartbeat.java
package com.smart.attendance.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * One GPS heartbeat ping from a student during an active session.
 * Written every ~60 s by the frontend via POST /location/heartbeat.
 * The GeofenceMonitorService reads these to detect sustained absence.
 */
@Entity
@Table(name = "location_heartbeat", indexes = {
    @Index(name = "idx_lh_session_student", columnList = "session_id, student_id"),
    @Index(name = "idx_lh_pinged_at",       columnList = "pinged_at"),
})
public class LocationHeartbeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "latitude",  nullable = false)
    private Double latitude;

    @Column(name = "longitude", nullable = false)
    private Double longitude;

    /** Distance from session centre in metres (computed by backend). */
    @Column(name = "distance_meters")
    private Double distanceMeters;

    /** Whether the student was inside the session geofence at this ping. */
    @Column(name = "inside_geofence")
    private Boolean insideGeofence;

    /** Client-reported GPS accuracy in metres (optional). */
    @Column(name = "accuracy_meters")
    private Double accuracyMeters;

    /**
     * ACTIVE  — inside geofence, all good
     * OUT     — outside geofence but within grace window
     * FLAGGED — outside geofence for longer than the threshold
     * GPS_OFF — client sent null/0 coords (GPS disabled)
     */
    @Column(name = "status", length = 20)
    private String status = "ACTIVE";

    @Column(name = "pinged_at", nullable = false)
    private LocalDateTime pingedAt;

    @PrePersist
    protected void onCreate() {
        if (this.pingedAt == null) this.pingedAt = LocalDateTime.now();
    }

    // ── Getters & Setters ──────────────────────────────────────────────────

    public Long getId()                          { return id; }
    public void setId(Long id)                   { this.id = id; }

    public Long getSessionId()                   { return sessionId; }
    public void setSessionId(Long v)             { this.sessionId = v; }

    public Long getStudentId()                   { return studentId; }
    public void setStudentId(Long v)             { this.studentId = v; }

    public Double getLatitude()                  { return latitude; }
    public void setLatitude(Double v)            { this.latitude = v; }

    public Double getLongitude()                 { return longitude; }
    public void setLongitude(Double v)           { this.longitude = v; }

    public Double getDistanceMeters()            { return distanceMeters; }
    public void setDistanceMeters(Double v)      { this.distanceMeters = v; }

    public Boolean getInsideGeofence()           { return insideGeofence; }
    public void setInsideGeofence(Boolean v)     { this.insideGeofence = v; }

    public Double getAccuracyMeters()            { return accuracyMeters; }
    public void setAccuracyMeters(Double v)      { this.accuracyMeters = v; }

    public String getStatus()                    { return status; }
    public void setStatus(String v)              { this.status = v; }

    public LocalDateTime getPingedAt()           { return pingedAt; }
    public void setPingedAt(LocalDateTime v)     { this.pingedAt = v; }
}