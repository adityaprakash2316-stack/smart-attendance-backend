package com.smart.attendance.controller;

import com.smart.attendance.model.Student;
import com.smart.attendance.service.StudentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    // ── Auth ───────────────────────────────────────────────────────────────────

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Student student) {
        try {
            Student saved = studentService.register(student);
            saved.setPassword(null);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        try {
            Map<String, Object> response = studentService.login(
                    body.get("email"), body.get("password"));
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Basic CRUD ─────────────────────────────────────────────────────────────

    @GetMapping
    public List<Student> getAll() {
        List<Student> students = studentService.findAll();
        students.forEach(s -> s.setPassword(null));
        return students;
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        return studentService.findById(id)
                .map(s -> { s.setPassword(null); return ResponseEntity.ok(s); })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/exists")
    public ResponseEntity<?> existsByCode(@RequestParam String code) {
        return ResponseEntity.ok(Map.of("exists", studentService.existsByCode(code)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Student body) {
        return studentService.findById(id).map(existing -> {
            if (body.getName()        != null) existing.setName(body.getName());
            if (body.getBatch()       != null) existing.setBatch(body.getBatch().toUpperCase().trim());
            if (body.getSemester()    != null) existing.setSemester(body.getSemester());
            if (body.getDepartment()  != null) existing.setDepartment(body.getDepartment());
            if (body.getStudentCode() != null) existing.setStudentCode(body.getStudentCode());
            Student saved = studentService.save(existing);
            saved.setPassword(null);
            return ResponseEntity.ok(saved);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        if (studentService.findById(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        studentService.deleteById(id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    // ── Password management ────────────────────────────────────────────────────

    /**
     * POST /students/{id}/reset-password
     * Admin action: resets password to the student's code, sets passwordChanged = false.
     */
    @PostMapping("/{id}/reset-password")
    public ResponseEntity<?> resetPassword(@PathVariable Long id) {
        try {
            studentService.resetPasswordToDefault(id);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Password reset successfully"
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /students/{id}/change-password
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
     *   No limit — user can change as many times as they want from profile.
     *
     * Both cases set passwordChanged = true on success.
     *
     * Response 200: { "success": true, "message": "...", "passwordChanged": true }
     * Response 400: { "error": "Current password is incorrect" }
     * Response 400: { "error": "newPassword is required" }
     * Response 400: { "error": "Password must be at least 8 characters" }
     * Response 404: { "error": "Student not found" }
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
                studentService.changePassword(id, currentPassword, newPassword);
            } else {
                // Case A: force-change screen — no verify, but only allowed once
                studentService.changePasswordForced(id, newPassword);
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

    // ── Device Binding ─────────────────────────────────────────────────────────

    @GetMapping("/fingerprint/{fingerprint}")
    public ResponseEntity<?> findByFingerprint(@PathVariable String fingerprint) {
        return studentService.findByFingerprint(fingerprint)
                .map(s -> { s.setPassword(null); return ResponseEntity.ok(s); })
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/device")
    public ResponseEntity<?> bindDevice(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            studentService.bindDevice(id, body.get("fingerprint"));
            return ResponseEntity.ok(Map.of("bound", true));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        }
    }

    // ── Face Registration ──────────────────────────────────────────────────────

    @PostMapping("/{id}/register-face")
    public ResponseEntity<?> registerFace(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            String faceEmbedding = body.get("faceEmbedding");
            if (faceEmbedding == null || faceEmbedding.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "faceEmbedding is required"));
            }
            Student updated = studentService.registerFace(id, faceEmbedding);
            return ResponseEntity.ok(Map.of(
                    "message",        "Face registered successfully",
                    "studentId",      updated.getId(),
                    "faceRegistered", true,
                    "registeredAt",   updated.getFaceRegisteredAt().toString()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * GET /students/{id}/face-embedding
     * Returns the stored face embedding for client-side comparison.
     */
    @GetMapping("/{id}/face-embedding")
    public ResponseEntity<?> getFaceEmbedding(@PathVariable Long id) {
        return studentService.findById(id)
                .map(s -> ResponseEntity.ok(Map.of(
                        "faceEmbedding",  s.getFaceEmbedding() != null ? s.getFaceEmbedding() : "",
                        "faceRegistered", Boolean.TRUE.equals(s.getFaceRegistered())
                )))
                .orElse(ResponseEntity.notFound().build());
    }

    // ── Face Status ────────────────────────────────────────────────────────────

    @GetMapping("/{id}/face-status")
    public ResponseEntity<?> faceStatus(@PathVariable Long id) {
        try {
            boolean registered = studentService.hasFaceRegistered(id);
            return ResponseEntity.ok(Map.of(
                    "studentId",      id,
                    "faceRegistered", registered
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── Face Verification ──────────────────────────────────────────────────────

    @PostMapping("/{id}/verify-face")
    public ResponseEntity<?> verifyFace(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            String faceEmbedding = body.get("faceEmbedding");
            if (faceEmbedding == null || faceEmbedding.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "faceEmbedding is required"));
            }
            boolean match = studentService.verifyFace(id, faceEmbedding);
            if (match) {
                return ResponseEntity.ok(Map.of(
                        "verified", true,
                        "message",  "Face verified successfully"
                ));
            } else {
                return ResponseEntity.status(401).body(Map.of(
                        "verified", false,
                        "message",  "Face does not match registered face"
                ));
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(400).body(Map.of(
                    "verified", false,
                    "error",    e.getMessage()
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
}