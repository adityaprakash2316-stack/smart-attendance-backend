package com.smart.attendance.dto;

public class TrustScoreResponse {

    // ── Total + Level ──────────────────────────────────────────────────────
    private int    totalScore;
    private String trustLevel;       // "PURE_SIGNAL" | "STABLE_LINK" | "FLUCTUATING_ENTITY" | "GHOST_WARNING" | "ANOMALY_DETECTED"
    private String trustLevelName;   // "Pure Signal" | "Stable Link" | ...
    private String color;            // "green" | "cyan" | "yellow" | "red" | "deep_red"
    private String explanation;      // Natural language from Neural Core AI

    // ── Per-signal scores (cyberpunk names) ────────────────────────────────
    private int spatialAnchorScore;   // Geofence          max 27
    private int networkLinkScore;     // College WiFi      max 20
    private int signalGhostsScore;    // WiFi Peers        max 15
    private int meshPulseScore;       // Bluetooth Mesh    max 15
    private int signalPurityScore;    // RSSI              max 10
    private int biometricGhostScore;  // Face Liveness     max  8
    private int patternShadowScore;   // Behavioral        max  5

    // ── Tamper detection ───────────────────────────────────────────────────
    private boolean scoreManipulated; // true if client score differs by > 15 pts
    private int     clientScore;      // what the frontend claimed
    private int     serverScore;      // what the backend calculated

    // ── Getters & Setters ──────────────────────────────────────────────────

    public int    getTotalScore()                   { return totalScore; }
    public void   setTotalScore(int v)              { this.totalScore = v; }

    public String getTrustLevel()                   { return trustLevel; }
    public void   setTrustLevel(String v)           { this.trustLevel = v; }

    public String getTrustLevelName()               { return trustLevelName; }
    public void   setTrustLevelName(String v)       { this.trustLevelName = v; }

    public String getColor()                        { return color; }
    public void   setColor(String v)                { this.color = v; }

    public String getExplanation()                  { return explanation; }
    public void   setExplanation(String v)          { this.explanation = v; }

    public int    getSpatialAnchorScore()           { return spatialAnchorScore; }
    public void   setSpatialAnchorScore(int v)      { this.spatialAnchorScore = v; }

    public int    getNetworkLinkScore()             { return networkLinkScore; }
    public void   setNetworkLinkScore(int v)        { this.networkLinkScore = v; }

    public int    getSignalGhostsScore()            { return signalGhostsScore; }
    public void   setSignalGhostsScore(int v)       { this.signalGhostsScore = v; }

    public int    getMeshPulseScore()               { return meshPulseScore; }
    public void   setMeshPulseScore(int v)          { this.meshPulseScore = v; }

    public int    getSignalPurityScore()            { return signalPurityScore; }
    public void   setSignalPurityScore(int v)       { this.signalPurityScore = v; }

    public int    getBiometricGhostScore()          { return biometricGhostScore; }
    public void   setBiometricGhostScore(int v)     { this.biometricGhostScore = v; }

    public int    getPatternShadowScore()           { return patternShadowScore; }
    public void   setPatternShadowScore(int v)      { this.patternShadowScore = v; }

    public boolean isScoreManipulated()             { return scoreManipulated; }
    public void    setScoreManipulated(boolean v)   { this.scoreManipulated = v; }

    public int    getClientScore()                  { return clientScore; }
    public void   setClientScore(int v)             { this.clientScore = v; }

    public int    getServerScore()                  { return serverScore; }
    public void   setServerScore(int v)             { this.serverScore = v; }
}