package com.smart.attendance.controller;

import com.smart.attendance.model.Teacher;
import com.smart.attendance.repository.TeacherRepository;
import com.smart.attendance.security.JwtUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final TeacherRepository teacherRepository;
    private final PasswordEncoder   passwordEncoder;
    private final JwtUtils          jwtUtils;

    public AdminController(TeacherRepository teacherRepository,
                           PasswordEncoder passwordEncoder,
                           JwtUtils jwtUtils) {
        this.teacherRepository = teacherRepository;
        this.passwordEncoder   = passwordEncoder;
        this.jwtUtils          = jwtUtils;
    }

    // ── REGISTER ─────────────────────────────────────────────────────────────
    // POST /admin/register
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String name  = body.get("name");
        String pass  = body.get("password");
        String code  = body.get("adminCode");

        if (email == null || pass == null || name == null) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "name, email, and password are required"));
        }

        if (teacherRepository.findByEmail(email).isPresent()) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "Email already registered"));
        }

        Teacher admin = new Teacher();
        admin.setName(name);
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(pass));
        admin.setRole("ADMIN");
        admin.setDepartment(body.getOrDefault("department", "Administration"));
        admin.setTeacherCode(code != null ? code : "ADMIN-" + System.currentTimeMillis());
        // ✅ No setStatus() — removed since Teacher model doesn't have it

        Teacher saved = teacherRepository.save(admin);

        return ResponseEntity.ok(Map.of(
            "id",      saved.getId(),
            "name",    saved.getName(),
            "email",   saved.getEmail(),
            "role",    saved.getRole(),
            "message", "Admin registered successfully"
        ));
    }

    // ── LOGIN ─────────────────────────────────────────────────────────────────
    // POST /admin/login
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String pass  = body.get("password");

        if (email == null || pass == null) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "email and password are required"));
        }

        Optional<Teacher> opt = teacherRepository.findByEmail(email);
        if (opt.isEmpty()) {
            return ResponseEntity.status(401)
                .body(Map.of("error", "Invalid credentials"));
        }

        Teacher teacher = opt.get();

        // Must be ADMIN role
        if (!"ADMIN".equals(teacher.getRole())) {
            return ResponseEntity.status(403)
                .body(Map.of("error", "Access denied: not an admin account"));
        }

        if (!passwordEncoder.matches(pass, teacher.getPassword())) {
            return ResponseEntity.status(401)
                .body(Map.of("error", "Invalid credentials"));
        }

        // ✅ Pass both subject and role to match JwtUtils.generateToken(String, String)
        String token = jwtUtils.generateToken(teacher.getEmail(), teacher.getRole());

        return ResponseEntity.ok(Map.of(
            "token",       token,
            "id",          teacher.getId(),
            "name",        teacher.getName(),
            "email",       teacher.getEmail(),
            "role",        teacher.getRole(),
            "department",  teacher.getDepartment() != null ? teacher.getDepartment() : "",
            "teacherCode", teacher.getTeacherCode() != null ? teacher.getTeacherCode() : ""
        ));
    }
}