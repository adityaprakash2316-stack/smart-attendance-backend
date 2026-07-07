package com.smart.attendance.controller;

import com.smart.attendance.dto.TrustScoreRequest;
import com.smart.attendance.dto.TrustScoreResponse;
import com.smart.attendance.model.BehavioralPattern;
import com.smart.attendance.service.BehavioralPatternService;
import com.smart.attendance.service.TrustScoringService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST layer for the Neural Trust Core.
 *
 * POST /trust/calculate         → score raw signals, returns full breakdown
 * GET  /trust/pattern/{id}      → fetch a student's behavioral baseline
 * GET  /trust/surveillance      → admin: list elevated-suspicion students
 * GET  /trust/repeat-offenders  → admin: list students with repeated flags
 */
@RestController
@RequestMapping("/trust")
public class TrustScoreController {

    private final TrustScoringService       scoringService;
    private final BehavioralPatternService  patternService;

    public TrustScoreController(TrustScoringService scoringService,
                                BehavioralPatternService patternService) {
        this.scoringService = scoringService;
        this.patternService = patternService;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SCORING
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Score a set of raw signals and return a complete Neural Trust breakdown.
     * Called by the frontend before submitting the attendance check-in.
     *
     * POST /trust/calculate
     * Body: TrustScoreRequest (all signals)
     * Returns: TrustScoreResponse (score, level, explanation, per-signal breakdown)
     */
    @PostMapping("/calculate")
    public ResponseEntity<?> calculate(@RequestBody TrustScoreRequest req) {
        try {
            BehavioralPattern pattern = req.getStudentId() != null
                    ? patternService.findOrCreate(req.getStudentId())
                    : null;

            TrustScoreResponse resp = scoringService.calculate(req, pattern);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // BEHAVIORAL PATTERNS
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Get the behavioral baseline for a specific student.
     * GET /trust/pattern/{studentId}
     */
    @GetMapping("/pattern/{studentId}")
    public ResponseEntity<?> getPattern(@PathVariable Long studentId) {
        try {
            BehavioralPattern p = patternService.findOrCreate(studentId);
            return ResponseEntity.ok(p);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // ADMIN — SURVEILLANCE
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Students whose suspicion level is >= threshold (default 50).
     * GET /trust/surveillance?threshold=50
     */
    @GetMapping("/surveillance")
    public ResponseEntity<?> getSurveillance(
            @RequestParam(defaultValue = "50") int threshold) {
        try {
            List<BehavioralPattern> elevated = patternService.getElevatedSurveillance(threshold);
            return ResponseEntity.ok(elevated);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Students with repeated recent flags.
     * GET /trust/repeat-offenders?minFlags=3
     */
    @GetMapping("/repeat-offenders")
    public ResponseEntity<?> getRepeatOffenders(
            @RequestParam(defaultValue = "3") int minFlags) {
        try {
            List<BehavioralPattern> offenders = patternService.getRepeatOffenders(minFlags);
            return ResponseEntity.ok(offenders);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
}