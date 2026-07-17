package com.smart.attendance.controller;

import com.smart.attendance.dto.FraudInvestigationResponse;
import com.smart.attendance.service.FraudInvestigationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for the AI Fraud Investigation Agent.
 *
 * POST /api/ai/fraud/investigate/{attendanceId}  → run (or re-run) the agent on a flagged check-in
 * GET  /api/ai/fraud/investigation/{attendanceId} → fetch the stored verdict, if one exists
 * GET  /api/ai/fraud/investigations               → list all stored verdicts (used by AdminFraudPanel)
 */
@RestController
@RequestMapping("/api/ai/fraud")
public class FraudInvestigationController {

    private final FraudInvestigationService fraudInvestigationService;

    public FraudInvestigationController(FraudInvestigationService fraudInvestigationService) {
        this.fraudInvestigationService = fraudInvestigationService;
    }

    @PostMapping("/investigate/{attendanceId}")
    public ResponseEntity<?> investigate(@PathVariable Long attendanceId) {
        try {
            FraudInvestigationResponse result = fraudInvestigationService.investigate(attendanceId);
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Fraud investigation failed: " + e.getMessage()));
        }
    }

    @GetMapping("/investigation/{attendanceId}")
    public ResponseEntity<?> getInvestigation(@PathVariable Long attendanceId) {
        return fraudInvestigationService.getStored(attendanceId)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "No investigation on file for attendance " + attendanceId)));
    }

    @GetMapping("/investigations")
    public ResponseEntity<List<FraudInvestigationResponse>> getAllInvestigations() {
        return ResponseEntity.ok(fraudInvestigationService.getAll());
    }
}