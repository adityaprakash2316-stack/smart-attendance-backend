package com.smart.attendance.controller;

import com.smart.attendance.model.VerificationResponse;
import com.smart.attendance.model.VerificationSession;
import com.smart.attendance.service.VerificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * REST endpoints for Live Presence Verification.
 *
 * POST /verification/start                        → teacher starts a check
 * POST /verification/{id}/respond                 → student submits face
 * POST /verification/{id}/close                   → teacher closes early
 * GET  /verification/{id}/responses               → get all responses (teacher view)
 * GET  /verification/active?sessionId={id}        → check if active session exists
 */
@RestController
@RequestMapping("/verification")
public class VerificationController {

    private final VerificationService verificationService;

    public VerificationController(VerificationService verificationService) {
        this.verificationService = verificationService;
    }

    // ── Teacher: start verification ───────────────────────────────────────────

    /**
     * POST /verification/start
     *
     * Body: {
     *   "attendanceSessionId": 5,
     *   "teacherId":           1,
     *   "batch":               "CE-A",
     *   "subject":             "DBMS",
     *   "teacherName":         "Prof. Shah",
     *   "timeoutSeconds":      60        // optional, defaults to 60
     * }
     *
     * Response 200: VerificationSession object
     * Response 400: { "error": "A verification is already active..." }
     */
    @PostMapping("/start")
    public ResponseEntity<?> startVerification(@RequestBody Map<String, Object> body) {
        try {
            Long   attendanceSessionId = Long.valueOf(body.get("attendanceSessionId").toString());
            Long   teacherId           = Long.valueOf(body.get("teacherId").toString());
            String batch               = (String) body.get("batch");
            String subject             = (String) body.getOrDefault("subject", "");
            String teacherName         = (String) body.getOrDefault("teacherName", "Teacher");
            int    timeoutSeconds      = Integer.parseInt(
                    body.getOrDefault("timeoutSeconds", 60).toString());

            VerificationSession session = verificationService.startVerification(
                    attendanceSessionId, teacherId, batch, subject, teacherName, timeoutSeconds);

            return ResponseEntity.ok(session);
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── Student: submit face verification ─────────────────────────────────────

    /**
     * POST /verification/{id}/respond
     *
     * Body: {
     *   "studentId":       42,
     *   "faceEmbedding":   "[0.1, 0.2, ...]"
     * }
     *
     * Response 200: { "status": "VERIFIED" | "FAILED", "message": "..." }
     * Response 400: { "error": "Session expired" | "Already submitted" }
     * Response 404: { "error": "Session not found" }
     */
    @PostMapping("/{id}/respond")
    public ResponseEntity<?> submitResponse(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        try {
            Long   studentId       = Long.valueOf(body.get("studentId").toString());
            String faceEmbedding   = (String) body.get("faceEmbedding");

            if (faceEmbedding == null || faceEmbedding.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "faceEmbedding is required"));
            }

            VerificationResponse response =
                    verificationService.submitResponse(id, studentId, faceEmbedding);

            String message = "VERIFIED".equals(response.getStatus())
                    ? "Identity verified successfully"
                    : "Face did not match. Please try again or contact your teacher.";

            return ResponseEntity.ok(Map.of(
                    "status",  response.getStatus(),
                    "message", message
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── Teacher: close session early ──────────────────────────────────────────

    /**
     * POST /verification/{id}/close
     *
     * Body: { "teacherId": 1 }
     *
     * Response 200: { "success": true }
     * Response 400: { "error": "Not authorized" }
     */
    @PostMapping("/{id}/close")
    public ResponseEntity<?> closeSession(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        try {
            Long teacherId = Long.valueOf(body.get("teacherId").toString());
            verificationService.closeSessionManually(id, teacherId);
            return ResponseEntity.ok(Map.of("success", true));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Teacher: get all responses ────────────────────────────────────────────

    /**
     * GET /verification/{id}/responses
     *
     * Response 200: [ { studentId, studentName, status, respondedAt, faceScore }, ... ]
     */
    @GetMapping("/{id}/responses")
    public ResponseEntity<?> getResponses(@PathVariable Long id) {
        List<VerificationResponse> responses = verificationService.getResponses(id);
        return ResponseEntity.ok(responses);
    }

    // ── Check active session ──────────────────────────────────────────────────

    /**
     * GET /verification/active?sessionId=5
     *
     * Response 200: { "active": true,  "verificationSessionId": 1, "expiresAt": "..." }
     *          or   { "active": false }
     */
    @GetMapping("/active")
    public ResponseEntity<?> getActiveSession(@RequestParam Long sessionId) {
        Optional<VerificationSession> active =
                verificationService.getActiveSession(sessionId);
        if (active.isPresent()) {
            VerificationSession vs = active.get();
            return ResponseEntity.ok(Map.of(
                    "active",                true,
                    "verificationSessionId", vs.getId(),
                    "expiresAt",             vs.getExpiresAt().toString(),
                    "timeoutSeconds",        vs.getTimeoutSeconds(),
                    "subject",               vs.getSubject() != null ? vs.getSubject() : ""
            ));
        }
        return ResponseEntity.ok(Map.of("active", false));
    }
}