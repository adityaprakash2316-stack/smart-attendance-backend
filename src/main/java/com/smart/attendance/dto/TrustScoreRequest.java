package com.smart.attendance.dto;

public class TrustScoreRequest {

    private Long    studentId;
    private Long    sessionId;

    // ── Spatial Anchor (Geofence) ──────────────────────────────────────────
    private Boolean insideGeofence;
    private Double  latitude;
    private Double  longitude;
    private Double  sessionLatitude;
    private Double  sessionLongitude;
    private Integer radiusMeters;

    // ── Network Link (WiFi) ────────────────────────────────────────────────
    private Boolean onWifi;
    private String  networkType;
    private String  wifiBssid;
    private String  sessionWifiBssid;

    // ── Signal Ghosts (WiFi Peers) ─────────────────────────────────────────
    private Integer wifiPeers;

    // ── Mesh Pulse (Bluetooth Mesh) ────────────────────────────────────────
    private Integer meshPeers;

    // ── Signal Purity (RSSI) ───────────────────────────────────────────────
    private Integer averageRssi;

    // ── Biometric Ghost (Face Liveness) ───────────────────────────────────
    private Boolean livenessVerified;
    private String  livenessChallenge;

    // ── Frontend pre-calculated score (used for tamper detection) ─────────
    private Integer clientTrustScore;

    // ── Getters & Setters ──────────────────────────────────────────────────

    public Long getStudentId()                  { return studentId; }
    public void setStudentId(Long v)            { this.studentId = v; }

    public Long getSessionId()                  { return sessionId; }
    public void setSessionId(Long v)            { this.sessionId = v; }

    public Boolean getInsideGeofence()          { return insideGeofence; }
    public void setInsideGeofence(Boolean v)    { this.insideGeofence = v; }

    public Double getLatitude()                 { return latitude; }
    public void setLatitude(Double v)           { this.latitude = v; }

    public Double getLongitude()                { return longitude; }
    public void setLongitude(Double v)          { this.longitude = v; }

    public Double getSessionLatitude()          { return sessionLatitude; }
    public void setSessionLatitude(Double v)    { this.sessionLatitude = v; }

    public Double getSessionLongitude()         { return sessionLongitude; }
    public void setSessionLongitude(Double v)   { this.sessionLongitude = v; }

    public Integer getRadiusMeters()            { return radiusMeters; }
    public void setRadiusMeters(Integer v)      { this.radiusMeters = v; }

    public Boolean getOnWifi()                  { return onWifi; }
    public void setOnWifi(Boolean v)            { this.onWifi = v; }

    public String getNetworkType()              { return networkType; }
    public void setNetworkType(String v)        { this.networkType = v; }

    public String getWifiBssid()                { return wifiBssid; }
    public void setWifiBssid(String v)          { this.wifiBssid = v; }

    public String getSessionWifiBssid()         { return sessionWifiBssid; }
    public void setSessionWifiBssid(String v)   { this.sessionWifiBssid = v; }

    public Integer getWifiPeers()               { return wifiPeers; }
    public void setWifiPeers(Integer v)         { this.wifiPeers = v; }

    public Integer getMeshPeers()               { return meshPeers; }
    public void setMeshPeers(Integer v)         { this.meshPeers = v; }

    public Integer getAverageRssi()             { return averageRssi; }
    public void setAverageRssi(Integer v)       { this.averageRssi = v; }

    public Boolean getLivenessVerified()        { return livenessVerified; }
    public void setLivenessVerified(Boolean v)  { this.livenessVerified = v; }

    public String getLivenessChallenge()        { return livenessChallenge; }
    public void setLivenessChallenge(String v)  { this.livenessChallenge = v; }

    public Integer getClientTrustScore()        { return clientTrustScore; }
    public void setClientTrustScore(Integer v)  { this.clientTrustScore = v; }
}