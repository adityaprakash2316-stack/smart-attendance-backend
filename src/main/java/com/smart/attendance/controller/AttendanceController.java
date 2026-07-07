package com.smart.attendance.controller;

import com.smart.attendance.dto.SubjectAttendanceSummary;
import com.smart.attendance.model.Attendance;
import com.smart.attendance.service.AttendanceService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    // ══════════════════════════════════════════════════════════════════════
    // CHECK-IN
    // ══════════════════════════════════════════════════════════════════════

    @PostMapping("/checkin")
    public ResponseEntity<?> checkIn(@RequestBody Attendance attendance,
                                     HttpServletRequest request) {
        try {
            Attendance saved = attendanceService.checkIn(attendance, extractIp(request));
            return ResponseEntity.ok(saved);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(409).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // FINALIZE
    // ══════════════════════════════════════════════════════════════════════

    @PatchMapping("/{id}/finalize")
    public ResponseEntity<?> finalizeAttendance(@PathVariable Long id) {
        try {
            Attendance finalized = attendanceService.finalizeAttendance(id);
            return ResponseEntity.ok(finalized);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(409).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // WIFI PEERS
    //
    // Kept ABOVE /session/{sessionId} so Spring matches the more specific
    // path first. If the generic mapping is evaluated first, Spring could
    // swallow "wifi-peers" as a session ID and return 404/400.
    //
    // Called by useSignalCollection.ts → fetchWifiPeers():
    //   GET /attendance/session/{sessionId}/wifi-peers?excludeStudentId=123
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/session/{sessionId}/wifi-peers")
    public ResponseEntity<?> getSessionWifiPeers(
            @PathVariable Long sessionId,
            @RequestParam(required = false) Long excludeStudentId) {
        try {
            long peerCount = attendanceService.countActiveStudentsOnWifi(
                sessionId, excludeStudentId
            );
            return ResponseEntity.ok(Map.of(
                "sessionId", sessionId,
                "peerCount", peerCount
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // LOOKUP BY SESSION — kept BELOW wifi-peers to avoid path conflict
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/session/{sessionId}")
    public List<Attendance> getBySession(@PathVariable Long sessionId) {
        return attendanceService.findBySessionId(sessionId);
    }

    // ══════════════════════════════════════════════════════════════════════
    // GENERIC CRUD
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping
    public List<Attendance> list() {
        return attendanceService.findAll();
    }

    @GetMapping("/spoof-alerts")
    public ResponseEntity<?> getSpoofAlerts() {
        try {
            return ResponseEntity.ok(attendanceService.findSpoofAlerts());
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        return attendanceService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public Attendance create(@RequestBody Attendance body) {
        return attendanceService.save(body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        attendanceService.deleteById(id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    // ══════════════════════════════════════════════════════════════════════
    // LOOKUP BY STUDENT
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/student/{studentId}")
    public List<Attendance> getByStudent(@PathVariable Long studentId) {
        return attendanceService.findByStudentId(studentId);
    }

    // ══════════════════════════════════════════════════════════════════════
    // SESSION COUNTS
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/count/{sessionId}")
    public ResponseEntity<?> countBySession(@PathVariable Long sessionId) {
        try {
            long present = attendanceService.countPresentBySessionId(sessionId);
            long pending = attendanceService.countTempPresentBySessionId(sessionId);
            long total   = attendanceService.countBySessionId(sessionId);
            long absent  = total - present - pending;
            return ResponseEntity.ok(Map.of(
                "present", present,
                "pending", pending,
                "absent",  Math.max(0, absent),
                "total",   total
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // SUBJECT SUMMARY
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/student/{studentId}/subject-summary")
    public ResponseEntity<?> getSubjectSummary(@PathVariable Long studentId) {
        try {
            List<SubjectAttendanceSummary> summary = attendanceService.getSubjectSummary(studentId);
            return ResponseEntity.ok(summary);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // FILTER
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/filter")
    public ResponseEntity<?> filter(
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) String batch,
            @RequestParam(required = false) String classroom,
            @RequestParam(required = false) String date) {
        try {
            List<Attendance> result = attendanceService.findAll().stream()
                .filter(a -> subject   == null || subject.isBlank()
                          || subject.equalsIgnoreCase(a.getSubject()))
                .filter(a -> batch     == null || batch.isBlank()
                          || batch.equalsIgnoreCase(a.getBatch()))
                .filter(a -> classroom == null || classroom.isBlank()
                          || classroom.equalsIgnoreCase(a.getClassroom()))
                .filter(a -> date      == null || date.isBlank()
                          || date.equals(a.getDate() != null ? a.getDate().toString() : ""))
                .toList();
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // ANALYTICS
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/analytics")
    public ResponseEntity<?> analytics() {
        try {
            List<Attendance> all = attendanceService.findAll();

            List<Attendance> present = all.stream()
                    .filter(a -> "PRESENT".equalsIgnoreCase(a.getFinalStatus()))
                    .toList();
            List<Attendance> pending = all.stream()
                    .filter(a -> "TEMP_PRESENT".equalsIgnoreCase(a.getFinalStatus()))
                    .toList();

            Map<String, Long> bySubject = present.stream()
                    .collect(Collectors.groupingBy(
                            a -> a.getSubject() != null ? a.getSubject() : "General",
                            Collectors.counting()));
            Map<String, Long> byBatch = present.stream()
                    .collect(Collectors.groupingBy(
                            a -> a.getBatch() != null ? a.getBatch() : "Unknown",
                            Collectors.counting()));

            long flaggedCount = all.stream()
                    .filter(a -> "FLAGGED".equalsIgnoreCase(a.getFinalStatus()))
                    .count();
            long fraudFlagged = all.stream()
                    .filter(a -> Boolean.TRUE.equals(a.isFlaggedForFraud()))
                    .count();
            long noLiveness = all.stream()
                    .filter(a -> !Boolean.TRUE.equals(a.isLivenessVerified()))
                    .count();

            return ResponseEntity.ok(Map.of(
                "total",        all.size(),
                "present",      present.size(),
                "pending",      pending.size(),
                "flagged",      flaggedCount,
                "fraudFlagged", fraudFlagged,
                "noLiveness",   noLiveness,
                "bySubject",    bySubject,
                "byBatch",      byBatch
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // FRAUD
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/flagged")
    public ResponseEntity<?> getFraudFlagged() {
        try {
            return ResponseEntity.ok(attendanceService.findFraudFlagged());
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // PREDICTIONS
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/predictions")
    public ResponseEntity<?> getPredictions() {
        try {
            return ResponseEntity.ok(attendanceService.predictAll());
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // EXCEL EXPORT
    // ══════════════════════════════════════════════════════════════════════

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel() {
        try {
            byte[] data     = attendanceService.exportToExcel();
            String filename = "attendance-" + LocalDate.now() + ".xlsx";
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + filename + "\"")
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .contentLength(data.length)
                    .body(data);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // ADMIN — one-time DB repair utilities
    //
    // POST /attendance/admin/backfill-status
    //   Assigns a correct finalStatus to any record where it is null, using
    //   the live SecuritySettings threshold (same logic as checkIn).
    //   Remove this endpoint once the bad caller is identified and fixed
    //   and the database is confirmed clean.
    // ══════════════════════════════════════════════════════════════════════

    @PostMapping("/admin/backfill-status")
    public ResponseEntity<?> backfillNullFinalStatus() {
        try {
            int fixed = attendanceService.backfillNullFinalStatus();
            return ResponseEntity.ok(Map.of(
                "fixed",   fixed,
                "message", fixed == 0
                    ? "No records needed backfilling."
                    : fixed + " record(s) updated. Check server logs for per-record detail."
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // DUPLICATE GUARD
    // ══════════════════════════════════════════════════════════════════════

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleDuplicate(DataIntegrityViolationException e) {
        return ResponseEntity.status(409)
                .body(Map.of("error", "Already checked in for this session."));
    }

    // ══════════════════════════════════════════════════════════════════════
    // PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════════════════

    private String extractIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) return real.trim();
        String ip = request.getRemoteAddr();
        return ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) ? "127.0.0.1" : ip;
    }
}