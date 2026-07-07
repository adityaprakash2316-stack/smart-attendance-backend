package com.smart.attendance.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Stores learned behavioral patterns for each student.
 * Updated after every successful check-in.
 * Used by TrustScoringService to detect anomalies (Pattern Shadow signal).
 */
@Entity
@Table(name = "behavioral_patterns")
public class BehavioralPattern {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", unique = true, nullable = false)
    private Long studentId;

    // ── Rolling averages (updated each check-in) ───────────────────────────

    @Column(name = "avg_trust_score")
    private Double avgTrustScore = 0.0;

    @Column(name = "avg_mesh_peers")
    private Double avgMeshPeers = 0.0;

    @Column(name = "avg_wifi_peers")
    private Double avgWifiPeers = 0.0;

    @Column(name = "avg_rssi")
    private Double avgRssi = -65.0;

    // ── Behavioral flags ───────────────────────────────────────────────────

    /** How many check-ins we have learned from */
    @Column(name = "check_in_count")
    private Integer checkInCount = 0;

    /** % of check-ins where student was on college WiFi */
    @Column(name = "wifi_consistency_pct")
    private Double wifiConsistencyPct = 0.0;

    /** % of check-ins where geofence passed */
    @Column(name = "geofence_consistency_pct")
    private Double geofenceConsistencyPct = 0.0;

    /** Accumulated suspicion score (0-100). Decays over time on clean check-ins */
    @Column(name = "suspicion_level")
    private Integer suspicionLevel = 0;

    /** Number of flagged check-ins in last 10 sessions */
    @Column(name = "recent_flags")
    private Integer recentFlags = 0;

    @Column(name = "last_updated")
    private LocalDateTime lastUpdated;

    // ── Lifecycle ──────────────────────────────────────────────────────────

    @PrePersist
    @PreUpdate
    protected void stamp() {
        this.lastUpdated = LocalDateTime.now();
    }

    // ── Getters & Setters ──────────────────────────────────────────────────

    public Long getId()                             { return id; }
    public void setId(Long v)                       { this.id = v; }

    public Long getStudentId()                      { return studentId; }
    public void setStudentId(Long v)                { this.studentId = v; }

    public Double getAvgTrustScore()                { return avgTrustScore != null ? avgTrustScore : 0.0; }
    public void   setAvgTrustScore(Double v)        { this.avgTrustScore = v; }

    public Double getAvgMeshPeers()                 { return avgMeshPeers != null ? avgMeshPeers : 0.0; }
    public void   setAvgMeshPeers(Double v)         { this.avgMeshPeers = v; }

    public Double getAvgWifiPeers()                 { return avgWifiPeers != null ? avgWifiPeers : 0.0; }
    public void   setAvgWifiPeers(Double v)         { this.avgWifiPeers = v; }

    public Double getAvgRssi()                      { return avgRssi != null ? avgRssi : -65.0; }
    public void   setAvgRssi(Double v)              { this.avgRssi = v; }

    public Integer getCheckInCount()                { return checkInCount != null ? checkInCount : 0; }
    public void    setCheckInCount(Integer v)       { this.checkInCount = v; }

    public Double getWifiConsistencyPct()           { return wifiConsistencyPct != null ? wifiConsistencyPct : 0.0; }
    public void   setWifiConsistencyPct(Double v)   { this.wifiConsistencyPct = v; }

    public Double getGeofenceConsistencyPct()       { return geofenceConsistencyPct != null ? geofenceConsistencyPct : 0.0; }
    public void   setGeofenceConsistencyPct(Double v) { this.geofenceConsistencyPct = v; }

    public Integer getSuspicionLevel()              { return suspicionLevel != null ? suspicionLevel : 0; }
    public void    setSuspicionLevel(Integer v)     { this.suspicionLevel = Math.min(100, Math.max(0, v)); }

    public Integer getRecentFlags()                 { return recentFlags != null ? recentFlags : 0; }
    public void    setRecentFlags(Integer v)        { this.recentFlags = v; }

    public LocalDateTime getLastUpdated()           { return lastUpdated; }
    public void          setLastUpdated(LocalDateTime v) { this.lastUpdated = v; }
}