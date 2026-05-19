package com.smart.attendance.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "mesh_peer_logs")
public class MeshPeerLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long sessionId;
    private Long studentId;
    private String studentName;

    private int peersDetected;
    private String peerIds;

    private String wifiBssid;
    private String wifiSsid;
    private boolean bssidMatch;
    private int wifiPeersDetected;
    private String networkType;
    private String localIp;

    private LocalDateTime timestamp;
    private int trustContribution;

    // ── GETTERS & SETTERS ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public int getPeersDetected() { return peersDetected; }
    public void setPeersDetected(int peersDetected) { this.peersDetected = peersDetected; }

    public String getPeerIds() { return peerIds; }
    public void setPeerIds(String peerIds) { this.peerIds = peerIds; }

    public String getWifiBssid() { return wifiBssid; }
    public void setWifiBssid(String wifiBssid) { this.wifiBssid = wifiBssid; }

    public String getWifiSsid() { return wifiSsid; }
    public void setWifiSsid(String wifiSsid) { this.wifiSsid = wifiSsid; }

    public boolean isBssidMatch() { return bssidMatch; }
    public void setBssidMatch(boolean bssidMatch) { this.bssidMatch = bssidMatch; }

    public int getWifiPeersDetected() { return wifiPeersDetected; }
    public void setWifiPeersDetected(int wifiPeersDetected) { this.wifiPeersDetected = wifiPeersDetected; }

    public String getNetworkType() { return networkType; }
    public void setNetworkType(String networkType) { this.networkType = networkType; }

    public String getLocalIp() { return localIp; }
    public void setLocalIp(String localIp) { this.localIp = localIp; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public int getTrustContribution() { return trustContribution; }
    public void setTrustContribution(int trustContribution) { this.trustContribution = trustContribution; }
}