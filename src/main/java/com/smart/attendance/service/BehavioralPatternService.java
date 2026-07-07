package com.smart.attendance.service;

import com.smart.attendance.model.Attendance;
import com.smart.attendance.model.BehavioralPattern;
import com.smart.attendance.repository.BehavioralPatternRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Learns and maintains each student's behavioral baseline.
 * Called after every successful check-in to update rolling averages.
 * The baseline feeds the Pattern Shadow signal in TrustScoringService.
 */
@Service
public class BehavioralPatternService {

    private static final Logger log = LoggerFactory.getLogger(BehavioralPatternService.class);

    /** Exponential moving average weight for new data (0.2 = slow learning) */
    private static final double ALPHA = 0.2;

    /** Suspicion penalty added per flagged check-in */
    private static final int SUSPICION_PENALTY  = 15;

    /** Suspicion decay per clean check-in */
    private static final int SUSPICION_DECAY    = 5;

    /** Recent flag window */
    private static final int FLAG_WINDOW        = 10;

    private final BehavioralPatternRepository repo;

    public BehavioralPatternService(BehavioralPatternRepository repo) {
        this.repo = repo;
    }

    // ══════════════════════════════════════════════════════════════════════
    // PUBLIC API
    // ══════════════════════════════════════════════════════════════════════

    /** Find (or create) the behavioral pattern for a student. */
    public BehavioralPattern findOrCreate(Long studentId) {
        return repo.findByStudentId(studentId).orElseGet(() -> {
            BehavioralPattern p = new BehavioralPattern();
            p.setStudentId(studentId);
            return repo.save(p);
        });
    }

    /**
     * Update the student's behavioral baseline after a completed check-in.
     * Uses exponential moving average so recent behavior has more weight.
     */
    @Transactional
    public void learn(Attendance saved) {
        if (saved.getStudentId() == null) return;

        BehavioralPattern p = findOrCreate(saved.getStudentId());
        int count = p.getCheckInCount() + 1;
        p.setCheckInCount(count);

        boolean isFlagged = "FLAGGED".equalsIgnoreCase(saved.getFinalStatus())
                         || Boolean.TRUE.equals(saved.isFlaggedForFraud());

        // ── EMA updates ───────────────────────────────────────────────────

        p.setAvgTrustScore(ema(p.getAvgTrustScore(), saved.getTrustScore(), count));
        p.setAvgMeshPeers(ema(p.getAvgMeshPeers(), saved.getMeshPeers(), count));
        p.setAvgWifiPeers(ema(p.getAvgWifiPeers(), saved.getWifiPeers(), count));

        if (saved.getAverageRssi() != 0) {
            p.setAvgRssi(ema(p.getAvgRssi(), saved.getAverageRssi(), count));
        }

        // ── WiFi consistency ──────────────────────────────────────────────
        double wifiHit = Boolean.TRUE.equals(saved.isOnWifi()) ? 100.0 : 0.0;
        p.setWifiConsistencyPct(ema(p.getWifiConsistencyPct(), wifiHit, count));

        // ── Geofence consistency ──────────────────────────────────────────
        double geoHit = Boolean.TRUE.equals(saved.isInsideGeofence()) ? 100.0 : 0.0;
        p.setGeofenceConsistencyPct(ema(p.getGeofenceConsistencyPct(), geoHit, count));

        // ── Suspicion tracking ────────────────────────────────────────────
        if (isFlagged) {
            p.setSuspicionLevel(p.getSuspicionLevel() + SUSPICION_PENALTY);
            p.setRecentFlags(Math.min(FLAG_WINDOW, p.getRecentFlags() + 1));
            log.warn("Suspicion raised for student {} → level {}", saved.getStudentId(), p.getSuspicionLevel());
        } else {
            p.setSuspicionLevel(Math.max(0, p.getSuspicionLevel() - SUSPICION_DECAY));
            if (p.getRecentFlags() > 0) p.setRecentFlags(p.getRecentFlags() - 1);
        }

        repo.save(p);
        log.debug("Behavioral pattern updated for student {} (count={})", saved.getStudentId(), count);
    }

    /**
     * Elevated surveillance students — those with suspicion >= threshold.
     * Used by admin dashboard to show high-risk students.
     */
    public List<BehavioralPattern> getElevatedSurveillance(int threshold) {
        return repo.findBySuspicionLevelGreaterThanEqualOrderBySuspicionLevelDesc(threshold);
    }

    /** Students with repeated recent flags */
    public List<BehavioralPattern> getRepeatOffenders(int minFlags) {
        return repo.findByRecentFlagsGreaterThanEqual(minFlags);
    }

    // ══════════════════════════════════════════════════════════════════════
    // HELPERS
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Exponential moving average.
     * For the first few check-ins we weight new data more heavily (simple average).
     * After 5+ check-ins, standard EMA smoothing kicks in.
     */
    private double ema(double current, double newValue, int count) {
        if (count <= 1)  return newValue;
        if (count <= 5)  return (current * (count - 1) + newValue) / count; // simple avg early
        return current * (1 - ALPHA) + newValue * ALPHA;
    }
}