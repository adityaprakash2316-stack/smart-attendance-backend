package com.smart.attendance.service;

import com.smart.attendance.model.Teacher;
import com.smart.attendance.repository.TeacherRepository;
import com.smart.attendance.security.JwtUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class TeacherService {

    private final TeacherRepository teacherRepository;
    private final JwtUtils jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public TeacherService(TeacherRepository teacherRepository, JwtUtils jwtUtil) {
        this.teacherRepository = teacherRepository;
        this.jwtUtil = jwtUtil;
    }

    // ── Auth ───────────────────────────────────────────────────────────────────

    @Transactional
    public Teacher register(Teacher teacher) {
        if (teacherRepository.existsByEmail(teacher.getEmail())) {
            throw new IllegalArgumentException("Email already registered");
        }
        if (teacher.getTeacherCode() != null &&
                teacherRepository.existsByTeacherCode(teacher.getTeacherCode())) {
            throw new IllegalArgumentException("Teacher code already in use");
        }
        teacher.setPassword(passwordEncoder.encode(teacher.getPassword()));
        teacher.setPasswordChanged(false);
        if (teacher.getRole() == null) teacher.setRole("TEACHER");
        return teacherRepository.save(teacher);
    }

    public Map<String, Object> login(String email, String password) {
        Teacher teacher = teacherRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));

        if (!passwordEncoder.matches(password, teacher.getPassword())) {
            throw new IllegalArgumentException("Invalid password");
        }

        String token = jwtUtil.generateToken(email, "TEACHER");

        Map<String, Object> response = new HashMap<>();
        response.put("token",           token);
        response.put("id",              teacher.getId());
        response.put("name",            teacher.getName());
        response.put("email",           teacher.getEmail());
        response.put("teacherCode",     teacher.getTeacherCode());
        response.put("department",      teacher.getDepartment());
        response.put("role",            teacher.getRole());
        response.put("passwordChanged", Boolean.TRUE.equals(teacher.getPasswordChanged()));
        return response;
    }

    // ── Basic CRUD ─────────────────────────────────────────────────────────────

    public List<Teacher> findAll() {
        return teacherRepository.findAll();
    }

    public Optional<Teacher> findById(Long id) {
        return teacherRepository.findById(id);
    }

    public boolean existsByCode(String code) {
        return teacherRepository.existsByTeacherCode(code);
    }

    public boolean existsByEmail(String email) {
        return teacherRepository.findByEmail(email).isPresent();
    }

    @Transactional
    public Teacher save(Teacher teacher) {
        return teacherRepository.save(teacher);
    }

    // ── Reset password (admin action) ─────────────────────────────────────────
    // Sets password back to the teacher's code and forces re-change on next login.

    @Transactional
    public void resetPasswordToDefault(Long teacherId) {
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));
        teacher.setPassword(passwordEncoder.encode(teacher.getTeacherCode()));
        teacher.setPasswordChanged(false);
        teacherRepository.save(teacher);
    }

    // ── Change password (with current-password verification) ──────────────────
    // Used by the Profile panel — verifies the current password before allowing
    // the change, then marks passwordChanged = true so the banner clears.

    @Transactional
    public void changePassword(Long teacherId, String currentPassword, String newPassword) {
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));

        if (!passwordEncoder.matches(currentPassword, teacher.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        teacher.setPassword(passwordEncoder.encode(newPassword));
        teacher.setPasswordChanged(true);
        teacherRepository.save(teacher);
    }

    // ── Change password (no verification — force-change screen) ───────────────
    // Used when the admin resets a password and the teacher is forced to change
    // it on first login, before the current password is known to them.
    // ✅ GUARD: Only allowed once — if passwordChanged is already true, block it.
    //    After this succeeds, the teacher must use the Profile panel to change again.

    @Transactional
    public void changePasswordForced(Long teacherId, String newPassword) {
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));

        // ✅ Block if already changed once via force-change screen
        if (Boolean.TRUE.equals(teacher.getPasswordChanged())) {
            throw new IllegalStateException(
                "Password has already been set. Use profile settings to change it.");
        }

        teacher.setPassword(passwordEncoder.encode(newPassword));
        teacher.setPasswordChanged(true);
        teacherRepository.save(teacher);
    }
}