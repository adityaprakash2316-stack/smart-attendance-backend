package com.smart.attendance.service;

import com.smart.attendance.model.Teacher;
import com.smart.attendance.repository.TeacherRepository;
import com.smart.attendance.security.JwtUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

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

    public Teacher register(Teacher teacher) {
        if (teacherRepository.existsByEmail(teacher.getEmail())) {
            throw new IllegalArgumentException("Email already registered");
        }
        teacher.setPassword(passwordEncoder.encode(teacher.getPassword()));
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
        response.put("token", token);
        response.put("id", teacher.getId());
        response.put("name", teacher.getName());
        response.put("email", teacher.getEmail());
        response.put("teacherCode", teacher.getTeacherCode());
        response.put("department", teacher.getDepartment());
        response.put("role", teacher.getRole());
        return response;
    }

    public List<Teacher> findAll() {
        return teacherRepository.findAll();
    }

    public Optional<Teacher> findById(Long id) {
        return teacherRepository.findById(id);
    }

    public boolean existsByCode(String code) {
        return teacherRepository.existsByTeacherCode(code);
    }

    public Teacher save(Teacher teacher) {
        return teacherRepository.save(teacher);
    }
}