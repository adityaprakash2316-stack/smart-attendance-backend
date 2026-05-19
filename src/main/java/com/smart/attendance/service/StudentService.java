package com.smart.attendance.service;

import com.smart.attendance.model.Student;
import com.smart.attendance.repository.StudentRepository;
import com.smart.attendance.security.JwtUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class StudentService {

    private final StudentRepository studentRepository;
    private final JwtUtils jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public StudentService(StudentRepository studentRepository, JwtUtils jwtUtil) {
        this.studentRepository = studentRepository;
        this.jwtUtil = jwtUtil;
    }

    // ── Auth ───────────────────────────────────────────────────────────────────

    @Transactional
    public Student register(Student student) {
        if (studentRepository.existsByEmail(student.getEmail())) {
            throw new IllegalArgumentException("Email already registered");
        }
        if (student.getStudentCode() != null &&
                studentRepository.existsByStudentCode(student.getStudentCode())) {
            throw new IllegalArgumentException("Student code already in use");
        }
        student.setPassword(passwordEncoder.encode(student.getPassword()));
        if (student.getRole() == null) student.setRole("STUDENT");
        if (student.getBatch() != null)
            student.setBatch(student.getBatch().toUpperCase().trim());
        return studentRepository.save(student);
    }

    public Map<String, Object> login(String email, String password) {
        Student student = studentRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Student not found"));

        if (!passwordEncoder.matches(password, student.getPassword())) {
            throw new IllegalArgumentException("Invalid password");
        }

        String token = jwtUtil.generateToken(email, "STUDENT");

        Map<String, Object> response = new HashMap<>();
        response.put("token", token);
        response.put("id", student.getId());
        response.put("name", student.getName());
        response.put("email", student.getEmail());
        response.put("batch", student.getBatch());
        response.put("semester", student.getSemester());
        response.put("studentCode", student.getStudentCode());
        response.put("department", student.getDepartment());
        response.put("role", student.getRole());
        response.put("faceRegistered", Boolean.TRUE.equals(student.getFaceRegistered()));
        return response;
    }

    // ── Basic CRUD ─────────────────────────────────────────────────────────────

    public List<Student> findAll() {
        return studentRepository.findAll();
    }

    public Optional<Student> findById(Long id) {
        return studentRepository.findById(id);
    }

    public Optional<Student> findByEmail(String email) {
        return studentRepository.findByEmail(email);
    }

    @Transactional
    public Student save(Student student) {
        return studentRepository.save(student);
    }

    @Transactional
    public void deleteById(Long id) {
        studentRepository.deleteById(id);
    }

    public boolean existsByCode(String code) {
        return studentRepository.existsByStudentCode(code);
    }

    // ── Device Binding ─────────────────────────────────────────────────────────

    public Optional<Student> findByFingerprint(String fingerprint) {
        return studentRepository.findByDeviceFingerprint(fingerprint);
    }

    @Transactional
    public void bindDevice(Long studentId, String fingerprint) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentId));
        student.setDeviceFingerprint(fingerprint);
        studentRepository.save(student);
    }

    // ── Face Registration ──────────────────────────────────────────────────────

    /**
     * Saves a face embedding (JSON array of 128 floats) for a student.
     * Called from POST /students/{id}/register-face
     */
    @Transactional
    public Student registerFace(Long studentId, String faceEmbedding) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentId));

        student.setFaceEmbedding(faceEmbedding);
        student.setFaceRegistered(true);
        student.setFaceRegisteredAt(LocalDateTime.now());

        return studentRepository.save(student);
    }

    public boolean hasFaceRegistered(Long studentId) {
        return studentRepository.findById(studentId)
                .map(s -> Boolean.TRUE.equals(s.getFaceRegistered()))
                .orElse(false);
    }

    // ── Face Verification ──────────────────────────────────────────────────────

    /**
     * Compares the live face embedding against the stored one using Euclidean distance.
     * Threshold of 0.5 is the standard face-api.js recommendation.
     * Called from POST /students/{id}/verify-face
     */
    public boolean verifyFace(Long studentId, String currentEmbeddingJson) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentId));

        if (!Boolean.TRUE.equals(student.getFaceRegistered()) || student.getFaceEmbedding() == null) {
            throw new IllegalStateException("Face not registered for this student. Please register first.");
        }

        return compareFaceEmbeddings(student.getFaceEmbedding(), currentEmbeddingJson, 0.5);
    }

    /**
     * Euclidean distance comparison between two face embedding JSON strings.
     * Returns true if distance < threshold (faces match).
     */
    private boolean compareFaceEmbeddings(String storedJson, String currentJson, double threshold) {
        try {
            double[] stored  = parseEmbedding(storedJson);
            double[] current = parseEmbedding(currentJson);

            if (stored.length != current.length) return false;

            double sumSquares = 0.0;
            for (int i = 0; i < stored.length; i++) {
                double diff = stored[i] - current[i];
                sumSquares += diff * diff;
            }

            return Math.sqrt(sumSquares) < threshold;

        } catch (Exception e) {
            return false;
        }
    }

    /** Parses a JSON array string like "[0.1, 0.2, ...]" into double[] */
    private double[] parseEmbedding(String json) {
        String trimmed = json.trim().replaceAll("[\\[\\]]", "");
        String[] parts = trimmed.split(",");
        double[] result = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            result[i] = Double.parseDouble(parts[i].trim());
        }
        return result;
    }
}