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
                .map(s -> {
                    s.setPassword(null);
                    return ResponseEntity.ok(s);
                })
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

    // ── Device Binding ─────────────────────────────────────────────────────────

    @GetMapping("/fingerprint/{fingerprint}")
    public ResponseEntity<?> findByFingerprint(@PathVariable String fingerprint) {
        return studentService.findByFingerprint(fingerprint)
                .map(s -> {
                    s.setPassword(null);
                    return ResponseEntity.ok(s);
                })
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
     *
     * Returns the stored face embedding so the frontend can do client-side
     * comparison without sending biometric data to the server on every check-in.
     *
     * Response:
     *   200  { "faceEmbedding": "[0.1,0.2,...]", "faceRegistered": true }
     *   200  { "faceEmbedding": null,             "faceRegistered": false }   ← not registered yet
     *   404  student not found
     */
    @GetMapping("/{id}/face-embedding")
    public ResponseEntity<?> getFaceEmbedding(@PathVariable Long id) {
        return studentService.findById(id)
                .map(s -> ResponseEntity.ok(Map.of(
                        "faceEmbedding",  s.getFaceEmbedding()  != null
                                          ? s.getFaceEmbedding()
                                          : "",                          // never null — avoids JSON null issues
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