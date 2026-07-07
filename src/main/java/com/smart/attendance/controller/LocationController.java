// src/main/java/com/smart/attendance/controller/LocationController.java
package com.smart.attendance.controller;

import com.smart.attendance.dto.LocationHeartbeatRequest;
import com.smart.attendance.model.LocationHeartbeat;
import com.smart.attendance.repository.LocationHeartbeatRepository;
import com.smart.attendance.service.GeofenceMonitorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for GPS tracking during a session.
 *
 * POST /location/heartbeat              — student pings their GPS every 60 s
 * GET  /location/session/{id}/live      — teacher: live positions of all students
 * GET  /location/session/{id}/student/{sid} — full ping history for one student
 * DELETE /location/session/{id}         — cleanup after session ends
 */
@RestController
@RequestMapping("/location")
public class LocationController {

    private final GeofenceMonitorService      monitorService;
    private final LocationHeartbeatRepository heartbeatRepo;

    public LocationController(GeofenceMonitorService      monitorService,
                              LocationHeartbeatRepository heartbeatRepo) {
        this.monitorService = monitorService;
        this.heartbeatRepo  = heartbeatRepo;
    }

    // ── Student pings GPS ──────────────────────────────────────────────────

    /**
     * POST /location/heartbeat
     * Body: { sessionId, studentId, latitude, longitude, accuracyMeters?, gpsDisabled? }
     *
     * Called by the frontend every 60 s while the session is active.
     * Returns the saved heartbeat with computed distanceMeters + status.
     */
    @PostMapping("/heartbeat")
    public ResponseEntity<?> heartbeat(@RequestBody LocationHeartbeatRequest req) {
        try {
            if (req.getSessionId() == null || req.getStudentId() == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "sessionId and studentId are required"));
            }
            LocationHeartbeat saved = monitorService.recordHeartbeat(req);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── Teacher live map ───────────────────────────────────────────────────

    /**
     * GET /location/session/{sessionId}/live
     * Returns the most recent heartbeat per student — used by teacher's live map.
     */
    @GetMapping("/session/{sessionId}/live")
    public ResponseEntity<?> getLivePositions(@PathVariable Long sessionId) {
        try {
            List<LocationHeartbeat> latest =
                    heartbeatRepo.findLatestPerStudentForSession(sessionId);
            return ResponseEntity.ok(latest);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * GET /location/session/{sessionId}/student/{studentId}
     * Full ping history for one student in a session (newest first).
     */
    @GetMapping("/session/{sessionId}/student/{studentId}")
    public ResponseEntity<?> getStudentHistory(
            @PathVariable Long sessionId,
            @PathVariable Long studentId) {
        try {
            List<LocationHeartbeat> history = heartbeatRepo
                    .findBySessionIdAndStudentIdOrderByPingedAtDesc(sessionId, studentId);
            return ResponseEntity.ok(history);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * DELETE /location/session/{sessionId}
     * Cleans up all heartbeats after session ends.
     * Called by SessionService.endSession().
     */
    @DeleteMapping("/session/{sessionId}")
    public ResponseEntity<?> clearSession(@PathVariable Long sessionId) {
        try {
            heartbeatRepo.deleteBySessionId(sessionId);
            return ResponseEntity.ok(Map.of("deleted", true));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
}