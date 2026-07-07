package com.smart.attendance.controller;

import com.smart.attendance.model.Teacher;
import com.smart.attendance.service.TeacherService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/teachers")
public class TeacherController {

    private final TeacherService teacherService;

    public TeacherController(TeacherService teacherService) {
        this.teacherService = teacherService;
    }

    // ── Auth ───────────────────────────────────────────────────────────────────

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Teacher teacher) {
        try {
            Teacher saved = teacherService.register(teacher);
            saved.setPassword(null);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        try {
            Map<String, Object> response = teacherService.login(
                    body.get("email"), body.get("password"));
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Basic CRUD ─────────────────────────────────────────────────────────────

    @GetMapping
    public List<Teacher> getAll() {
        List<Teacher> teachers = teacherService.findAll();
        teachers.forEach(t -> t.setPassword(null));
        return teachers;
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        return teacherService.findById(id)
                .map(t -> { t.setPassword(null); return ResponseEntity.ok(t); })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/exists")
    public ResponseEntity<?> existsByCode(@RequestParam String code) {
        return ResponseEntity.ok(Map.of("exists", teacherService.existsByCode(code)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Teacher updated) {
        return teacherService.findById(id).map(existing -> {
            if (updated.getName()       != null) existing.setName(updated.getName());
            if (updated.getDepartment() != null) existing.setDepartment(updated.getDepartment());
            Teacher saved = teacherService.save(existing);
            saved.setPassword(null);
            return ResponseEntity.ok(saved);
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── Password management ────────────────────────────────────────────────────

    /**
     * POST /teachers/{id}/reset-password
     * Admin action: resets password to the teacher's code, sets passwordChanged = false.
     */
    @PostMapping("/{id}/reset-password")
    public ResponseEntity<?> resetPassword(@PathVariable Long id) {
        try {
            teacherService.resetPasswordToDefault(id);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Password reset successfully"
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /teachers/{id}/change-password
     *
     * Handles two cases in one endpoint:
     *
     * Case A — Force-change screen (first login / after admin reset):
     *   Body: { "newPassword": "abc123XY!" }
     *   No currentPassword supplied → skips verification, sets new password directly.
     *   ✅ GUARD: If passwordChanged is already true, returns 409 Conflict.
     *             This prevents the force-change screen from being used more than once.
     *
     * Case B — Profile settings panel (user-initiated change):
     *   Body: { "currentPassword": "oldPass", "newPassword": "abc123XY!" }
     *   currentPassword supplied → verifies against stored hash before changing.
     *   No limit — teacher can change as many times as they want from profile.
     *
     * Both cases set passwordChanged = true on success.
     *
     * Response 200: { "success": true, "message": "...", "passwordChanged": true }
     * Response 400: { "error": "Current password is incorrect" }
     * Response 400: { "error": "newPassword is required" }
     * Response 400: { "error": "Password must be at least 8 characters" }
     * Response 404: { "error": "Teacher not found" }
     * Response 409: { "error": "Password has already been set. Use profile settings to change it." }
     */
    @PostMapping("/{id}/change-password")
    public ResponseEntity<?> changePassword(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            String newPassword     = body.get("newPassword");
            String currentPassword = body.get("currentPassword"); // optional

            if (newPassword == null || newPassword.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "newPassword is required"));
            }

            if (newPassword.length() < 8) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Password must be at least 8 characters"));
            }

            if (currentPassword != null && !currentPassword.isBlank()) {
                // Case B: profile panel — verify current password, no usage limit
                teacherService.changePassword(id, currentPassword, newPassword);
            } else {
                // Case A: force-change screen — no verify, but only allowed once
                teacherService.changePasswordForced(id, newPassword);
            }

            return ResponseEntity.ok(Map.of(
                    "success",         true,
                    "message",         "Password changed successfully",
                    "passwordChanged", true
            ));
        } catch (IllegalArgumentException e) {
            String msg = e.getMessage();
            if (msg != null && msg.toLowerCase().contains("not found")) {
                return ResponseEntity.status(404).body(Map.of("error", msg));
            }
            return ResponseEntity.status(400).body(Map.of("error", msg));
        } catch (IllegalStateException e) {
            // ✅ Thrown by changePasswordForced when passwordChanged is already true
            return ResponseEntity.status(409).body(Map.of("error", e.getMessage()));
        }
    }
}