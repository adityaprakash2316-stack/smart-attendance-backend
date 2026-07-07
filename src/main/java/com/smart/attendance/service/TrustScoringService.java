package com.smart.attendance.service;

import com.smart.attendance.dto.TrustScoreRequest;
import com.smart.attendance.dto.TrustScoreResponse;
import com.smart.attendance.model.BehavioralPattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * ╔══════════════════════════════════════════════════════════════╗
 * ║              NEURAL TRUST CORE — SCORING ENGINE             ║
 * ║                                                              ║
 * ║  Calculates a 0-100 trust score from 7 weighted signals.    ║
 * ║  Each signal maps to a cyberpunk identity (Spatial Anchor,  ║
 * ║  Network Link, Signal Ghosts, Mesh Pulse, Signal Purity,    ║
 * ║  Biometric Ghost, Pattern Shadow).                          ║
 * ║                                                              ║
 * ║  Signal weights (no fingerprint, total = 100):              ║
 * ║    Spatial Anchor  (Geofence)      → 27 pts                 ║
 * ║    Network Link    (WiFi)          → 20 pts                 ║
 * ║    Signal Ghosts   (WiFi Peers)    → 15 pts                 ║
 * ║    Mesh Pulse      (BT Mesh Peers) → 15 pts                 ║
 * ║    Signal Purity   (RSSI)          → 10 pts                 ║
 * ║    Biometric Ghost (Face Liveness) →  8 pts                 ║
 * ║    Pattern Shadow  (Behavioral)    →  5 pts                 ║
 * ╚══════════════════════════════════════════════════════════════╝
 */
@Service
public class TrustScoringService {

    private static final Logger log = LoggerFactory.getLogger(TrustScoringService.class);

    // ── Signal maxima ──────────────────────────────────────────────────────
    public static final int MAX_SPATIAL_ANCHOR   = 27;
    public static final int MAX_NETWORK_LINK     = 20;
    public static final int MAX_SIGNAL_GHOSTS    = 15;
    public static final int MAX_MESH_PULSE       = 15;
    public static final int MAX_SIGNAL_PURITY    = 10;
    public static final int MAX_BIOMETRIC_GHOST  =  8;
    public static final int MAX_PATTERN_SHADOW   =  5;

    // ── Trust level thresholds ─────────────────────────────────────────────
    private static final int PURE_SIGNAL_MIN   = 95;
    private static final int STABLE_LINK_MIN   = 80;
    private static final int FLUCTUATING_MIN   = 60;
    private static final int GHOST_WARNING_MIN = 40;
    // below 40 → ANOMALY_DETECTED

    // ── Score tamper tolerance ────────────────────────────────────────────
    private static final int TAMPER_TOLERANCE = 15;

    // ══════════════════════════════════════════════════════════════════════
    // PUBLIC API
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Calculate the full Neural Trust Score from raw signals.
     *
     * @param req     raw signals from the student's device
     * @param pattern the student's learned behavioral baseline (may be null for first check-in)
     * @return complete score response with per-signal breakdown, level, and explanation
     */
    public TrustScoreResponse calculate(TrustScoreRequest req, BehavioralPattern pattern) {

        // ── Per-signal calculation ─────────────────────────────────────────
        int spatialAnchor  = calcSpatialAnchor(req);
        int networkLink    = calcNetworkLink(req);
        int signalGhosts   = calcSignalGhosts(req);
        int meshPulse      = calcMeshPulse(req);
        int signalPurity   = calcSignalPurity(req);
        int biometricGhost = calcBiometricGhost(req);
        int patternShadow  = calcPatternShadow(req, pattern);

        int serverScore = clamp(spatialAnchor + networkLink + signalGhosts
                              + meshPulse + signalPurity + biometricGhost + patternShadow);

        // ── Build response ─────────────────────────────────────────────────
        TrustScoreResponse resp = new TrustScoreResponse();
        resp.setTotalScore(serverScore);
        resp.setServerScore(serverScore);

        resp.setSpatialAnchorScore(spatialAnchor);
        resp.setNetworkLinkScore(networkLink);
        resp.setSignalGhostsScore(signalGhosts);
        resp.setMeshPulseScore(meshPulse);
        resp.setSignalPurityScore(signalPurity);
        resp.setBiometricGhostScore(biometricGhost);
        resp.setPatternShadowScore(patternShadow);

        // ── Tamper detection ───────────────────────────────────────────────
        if (req.getClientTrustScore() != null) {
            int clientScore = req.getClientTrustScore();
            resp.setClientScore(clientScore);
            boolean tampered = Math.abs(clientScore - serverScore) > TAMPER_TOLERANCE;
            resp.setScoreManipulated(tampered);
            if (tampered) {
                log.warn("⚠ Score tamper detected — student {} claimed {} but server calculated {}",
                        req.getStudentId(), clientScore, serverScore);
            }
        }

        // ── Trust level + explanation ──────────────────────────────────────
        applyTrustLevel(resp);
        generateExplanation(resp, req);

        log.info("Neural Trust Score: {} ({}) — student {} | signals: geo={} wifi={} wifiP={} mesh={} rssi={} bio={} pat={}",
                serverScore, resp.getTrustLevelName(), req.getStudentId(),
                spatialAnchor, networkLink, signalGhosts, meshPulse,
                signalPurity, biometricGhost, patternShadow);

        return resp;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SIGNAL CALCULATORS
    // ══════════════════════════════════════════════════════════════════════

    /** Spatial Anchor — geofence accuracy (0-27 pts) */
    private int calcSpatialAnchor(TrustScoreRequest req) {
        if (!Boolean.TRUE.equals(req.getInsideGeofence())) return 0;

        // If we have exact coords and session center, give partial credit based on closeness
        if (req.getLatitude() != null && req.getSessionLatitude() != null
                && req.getSessionLongitude() != null) {
            double dist = haversineMeters(
                req.getSessionLatitude(), req.getSessionLongitude(),
                req.getLatitude(),        req.getLongitude());
            int radius = req.getRadiusMeters() != null ? req.getRadiusMeters() : 100;

            if (dist <= radius * 0.25)  return MAX_SPATIAL_ANCHOR;         // core zone   → full
            if (dist <= radius * 0.60)  return MAX_SPATIAL_ANCHOR * 3 / 4; // mid zone    → 75%
            if (dist <= radius)         return MAX_SPATIAL_ANCHOR / 2;     // edge zone   → 50%
        }

        // Boolean geofence pass without coords
        return MAX_SPATIAL_ANCHOR * 3 / 4;
    }

    /** Network Link — college WiFi presence (0-20 pts) */
    private int calcNetworkLink(TrustScoreRequest req) {
        if (!Boolean.TRUE.equals(req.getOnWifi())) return 0;

        // BSSID exact match with session WiFi → perfect
        if (req.getWifiBssid() != null && req.getSessionWifiBssid() != null
                && req.getWifiBssid().equalsIgnoreCase(req.getSessionWifiBssid())) {
            return MAX_NETWORK_LINK;
        }

        // On WiFi but can't confirm BSSID → 75%
        return MAX_NETWORK_LINK * 3 / 4;
    }

    /** Signal Ghosts — WiFi peer count (0-15 pts) */
    private int calcSignalGhosts(TrustScoreRequest req) {
        int peers = req.getWifiPeers() != null ? req.getWifiPeers() : 0;
        if (peers >= 6) return MAX_SIGNAL_GHOSTS;
        if (peers >= 4) return MAX_SIGNAL_GHOSTS * 4 / 5;
        if (peers >= 2) return MAX_SIGNAL_GHOSTS * 3 / 5;
        if (peers == 1) return MAX_SIGNAL_GHOSTS * 2 / 5;
        return 0;
    }

    /** Mesh Pulse — Bluetooth mesh peer count (0-15 pts) */
    private int calcMeshPulse(TrustScoreRequest req) {
        int peers = req.getMeshPeers() != null ? req.getMeshPeers() : 0;
        if (peers >= 4) return MAX_MESH_PULSE;
        if (peers >= 3) return MAX_MESH_PULSE * 4 / 5;
        if (peers >= 2) return MAX_MESH_PULSE * 3 / 5;
        if (peers == 1) return MAX_MESH_PULSE * 2 / 5;
        return 0;
    }

    /** Signal Purity — RSSI signal strength (0-10 pts) */
    private int calcSignalPurity(TrustScoreRequest req) {
        Integer rssi = req.getAverageRssi();
        if (rssi == null) return MAX_SIGNAL_PURITY / 2; // assume medium if unknown

        // RSSI scale: -30 (excellent) to -100+ (unusable)
        if (rssi >= -45) return MAX_SIGNAL_PURITY;          // excellent
        if (rssi >= -60) return MAX_SIGNAL_PURITY * 4 / 5;  // good
        if (rssi >= -70) return MAX_SIGNAL_PURITY * 3 / 5;  // fair
        if (rssi >= -80) return MAX_SIGNAL_PURITY * 2 / 5;  // weak
        if (rssi >= -90) return MAX_SIGNAL_PURITY / 5;      // very weak
        return 0;                                            // unusable
    }

    /** Biometric Ghost — face liveness verified (0-8 pts) */
    private int calcBiometricGhost(TrustScoreRequest req) {
        return Boolean.TRUE.equals(req.getLivenessVerified()) ? MAX_BIOMETRIC_GHOST : 0;
    }

    /**
     * Pattern Shadow — behavioral consistency (0-5 pts).
     * New students (< 3 check-ins) get benefit of the doubt.
     * Penalised if current signals deviate significantly from their norm.
     */
    private int calcPatternShadow(TrustScoreRequest req, BehavioralPattern pattern) {
        if (pattern == null || pattern.getCheckInCount() < 3) {
            return MAX_PATTERN_SHADOW; // not enough history — assume clean
        }

        int penalty = 0;

        // Unusual mesh peer count
        double meshDelta = Math.abs(
            (req.getMeshPeers() != null ? req.getMeshPeers() : 0) - pattern.getAvgMeshPeers());
        if (meshDelta > 3) penalty++;

        // Unusual WiFi peer count
        double wifiPeerDelta = Math.abs(
            (req.getWifiPeers() != null ? req.getWifiPeers() : 0) - pattern.getAvgWifiPeers());
        if (wifiPeerDelta > 3) penalty++;

        // Student usually on college WiFi but not today
        if (pattern.getWifiConsistencyPct() > 80
                && !Boolean.TRUE.equals(req.getOnWifi())) {
            penalty += 2;
        }

        // High suspicion accumulation
        if (pattern.getSuspicionLevel() > 50) penalty++;

        return Math.max(0, MAX_PATTERN_SHADOW - penalty);
    }

    // ══════════════════════════════════════════════════════════════════════
    // TRUST LEVEL + EXPLANATION
    // ══════════════════════════════════════════════════════════════════════

    private void applyTrustLevel(TrustScoreResponse r) {
        int s = r.getTotalScore();
        if      (s >= PURE_SIGNAL_MIN)   { r.setTrustLevel("PURE_SIGNAL");        r.setTrustLevelName("Pure Signal");        r.setColor("green");    }
        else if (s >= STABLE_LINK_MIN)   { r.setTrustLevel("STABLE_LINK");        r.setTrustLevelName("Stable Link");        r.setColor("cyan");     }
        else if (s >= FLUCTUATING_MIN)   { r.setTrustLevel("FLUCTUATING_ENTITY"); r.setTrustLevelName("Fluctuating Entity"); r.setColor("yellow");   }
        else if (s >= GHOST_WARNING_MIN) { r.setTrustLevel("GHOST_WARNING");      r.setTrustLevelName("Ghost Warning");      r.setColor("red");      }
        else                             { r.setTrustLevel("ANOMALY_DETECTED");   r.setTrustLevelName("Anomaly Detected");   r.setColor("deep_red"); }
    }

    private void generateExplanation(TrustScoreResponse r, TrustScoreRequest req) {
        List<String> weak   = new ArrayList<>();
        List<String> strong = new ArrayList<>();

        if (r.getSpatialAnchorScore() == 0)                        weak.add("Spatial Anchor offline");
        else if (r.getSpatialAnchorScore() == MAX_SPATIAL_ANCHOR)  strong.add("Spatial Anchor locked");

        if (r.getNetworkLinkScore() == 0)                          weak.add("Network Link absent");
        else if (r.getNetworkLinkScore() == MAX_NETWORK_LINK)      strong.add("Network Link verified");

        if (r.getSignalGhostsScore() == 0)                         weak.add("Signal Ghosts silent");
        if (r.getMeshPulseScore() == 0)                            weak.add("Mesh Pulse undetected");

        if (r.getBiometricGhostScore() == 0)                       weak.add("Biometric Ghost unconfirmed");
        else                                                        strong.add("Biometric Ghost confirmed");

        if (r.isScoreManipulated())                                 weak.add("Score integrity compromised");

        StringBuilder sb = new StringBuilder();
        sb.append("Trust Score: ").append(r.getTotalScore()).append(". ");

        switch (r.getTrustLevel()) {
            case "PURE_SIGNAL"        -> sb.append("All systems nominal. Identity fully confirmed. Cleared for entry.");
            case "STABLE_LINK"        -> {
                sb.append("Identity stable. ");
                if (!weak.isEmpty()) sb.append("Minor degradation: ").append(String.join(", ").toLowerCase()).append(".");
                else sb.append("Signal integrity maintained.");
            }
            case "FLUCTUATING_ENTITY" -> {
                sb.append("Reason: ").append(String.join(". ", weak)).append(". ");
                sb.append("Possible interference detected. Monitoring active.");
            }
            case "GHOST_WARNING"      -> {
                sb.append("Reason: ").append(String.join(". ", weak)).append(". ");
                sb.append("Possible signal spoofing detected. Recommend manual verification.");
            }
            case "ANOMALY_DETECTED"   -> {
                sb.append("CRITICAL. Reason: ").append(String.join(". ", weak)).append(". ");
                sb.append("Identity cannot be confirmed. Auto-review initiated.");
            }
        }

        r.setExplanation(sb.toString());
    }

    // ══════════════════════════════════════════════════════════════════════
    // HELPERS
    // ══════════════════════════════════════════════════════════════════════

    private int clamp(int v) { return Math.min(100, Math.max(0, v)); }

    private double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6_371_000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}