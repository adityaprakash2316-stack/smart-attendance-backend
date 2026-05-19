package com.smart.attendance.controller;

import com.smart.attendance.dto.OverrideRequest;
import com.smart.attendance.dto.SessionExportRow;
import com.smart.attendance.model.Attendance;
import com.smart.attendance.model.Session;
import com.smart.attendance.repository.AttendanceRepository;
import com.smart.attendance.service.AttendanceService;
import com.smart.attendance.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/sessions")
public class SessionController {

    private final SessionService        sessionService;
    private final AttendanceService     attendanceService;
    private final AttendanceRepository  attendanceRepository;

    public SessionController(SessionService sessionService,
                             AttendanceService attendanceService,
                             AttendanceRepository attendanceRepository) {
        this.sessionService       = sessionService;
        this.attendanceService    = attendanceService;
        this.attendanceRepository = attendanceRepository;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SESSION CRUD
    // ══════════════════════════════════════════════════════════════════════

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Session session, HttpServletRequest request) {
        try {
            session.setTeacherIp(extractIp(request));
            return ResponseEntity.ok(sessionService.createSession(session));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping
    public List<Session> getAll() {
        return sessionService.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        return sessionService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Session updated) {
        return sessionService.findById(id).map(existing -> {
            if (updated.getSubject()      != null) existing.setSubject(updated.getSubject());
            if (updated.getClassroom()    != null) existing.setClassroom(updated.getClassroom());
            if (updated.getBatch()        != null) existing.setBatch(updated.getBatch());
            if (updated.getRadiusMeters() > 0)     existing.setRadiusMeters(updated.getRadiusMeters());
            existing.setWifiLocked(updated.isWifiLocked());
            if (updated.getWifiName()  != null) existing.setWifiName(updated.getWifiName());
            if (updated.getWifiBssid() != null) existing.setWifiBssid(updated.getWifiBssid());
            return ResponseEntity.ok(sessionService.save(existing));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        sessionService.deleteById(id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    // ══════════════════════════════════════════════════════════════════════
    // SESSION LIFECYCLE
    // ══════════════════════════════════════════════════════════════════════

    @PutMapping("/{id}/end")
    public ResponseEntity<?> endSession(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(sessionService.endSession(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // FILTERED LOOKUPS
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/active")
    public ResponseEntity<?> getActive(@RequestParam(required = false) String batch) {
        List<Session> sessions = (batch != null && !batch.isBlank())
                ? sessionService.getActiveSessionsByBatch(batch)
                : sessionService.getActiveSessions();
        return ResponseEntity.ok(sessions);
    }

    @GetMapping("/teacher/{teacherId}")
    public List<Session> getByTeacher(@PathVariable String teacherId) {
        return sessionService.getSessionsByTeacher(teacherId);
    }

    @GetMapping("/teacher/{teacherId}/active")
    public List<Session> getActiveByTeacher(@PathVariable String teacherId) {
        return sessionService.getActiveSessionsByTeacher(teacherId);
    }

    // ══════════════════════════════════════════════════════════════════════
    // ATTENDANCE — live count, override, export
    // ══════════════════════════════════════════════════════════════════════

    /** Live check-in count for a session (used by teacher dashboard). */
    @GetMapping("/count/{sessionId}")
    public ResponseEntity<?> countAttendance(@PathVariable Long sessionId) {
        return ResponseEntity.ok(attendanceRepository.countBySessionId(sessionId));
    }

    /**
     * Teacher manually overrides a student's attendance status.
     * PUT /sessions/{sessionId}/attendance/{studentId}/override
     * Body: { "status": "PRESENT"|"ABSENT", "reason": "...", "teacherId": "..." }
     */
    @PutMapping("/{sessionId}/attendance/{studentId}/override")
    public ResponseEntity<?> overrideAttendance(
            @PathVariable Long sessionId,
            @PathVariable Long studentId,
            @RequestBody OverrideRequest req) {
        try {
            String status = req.getStatus();
            if (status == null
                    || (!status.equalsIgnoreCase("PRESENT") && !status.equalsIgnoreCase("ABSENT"))) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "status must be PRESENT or ABSENT"));
            }
            Attendance updated = attendanceService.overrideAttendance(sessionId, studentId, req);
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Returns all attendance records for a session as export-safe DTOs.
     * GET /sessions/{sessionId}/export
     */
    @GetMapping("/{sessionId}/export")
    public ResponseEntity<?> exportSession(@PathVariable Long sessionId) {
        try {
            List<SessionExportRow> rows = attendanceService.getSessionExport(sessionId);
            return ResponseEntity.ok(rows);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Extracts real client IP, respecting reverse-proxy headers.
     * Normalises loopback IPv6 to "127.0.0.1".
     */
    private String extractIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) return real.trim();
        String ip = request.getRemoteAddr();
        return ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) ? "127.0.0.1" : ip;
    }
}