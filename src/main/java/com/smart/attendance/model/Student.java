package com.smart.attendance.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "students")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(unique = true, nullable = false)
    private String email;

    private String password;
    private String batch;
    private String semester;

    @Column(name = "student_code", unique = true)
    private String studentCode;

    private String department;
    private String role = "STUDENT";

    @Column(name = "device_fingerprint")
    private String deviceFingerprint;

    // ── Face Recognition ──────────────────────────────────────────────────────

    /** JSON array string of 128 floats — the face descriptor from face-api.js */
    @Column(name = "face_embedding", columnDefinition = "TEXT")
    private String faceEmbedding;

    @Column(name = "face_registered", nullable = false)
    private Boolean faceRegistered = false;

    @Column(name = "face_registered_at")
    private LocalDateTime faceRegisteredAt;

    // ── Password Security ─────────────────────────────────────────────────────

    @Column(name = "password_changed", nullable = false)
    private Boolean passwordChanged = false;

    // ── Audit ─────────────────────────────────────────────────────────────────

    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.faceRegistered == null) this.faceRegistered = false;
        if (this.passwordChanged == null) this.passwordChanged = false;
    }

    // ── Getters & Setters ─────────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getBatch() { return batch; }
    public void setBatch(String batch) { this.batch = batch; }

    public String getSemester() { return semester; }
    public void setSemester(String semester) { this.semester = semester; }

    public String getStudentCode() { return studentCode; }
    public void setStudentCode(String studentCode) { this.studentCode = studentCode; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getDeviceFingerprint() { return deviceFingerprint; }
    public void setDeviceFingerprint(String deviceFingerprint) { this.deviceFingerprint = deviceFingerprint; }

    public String getFaceEmbedding() { return faceEmbedding; }
    public void setFaceEmbedding(String faceEmbedding) { this.faceEmbedding = faceEmbedding; }

    public Boolean getFaceRegistered() { return faceRegistered; }
    public void setFaceRegistered(Boolean faceRegistered) { this.faceRegistered = faceRegistered; }

    public LocalDateTime getFaceRegisteredAt() { return faceRegisteredAt; }
    public void setFaceRegisteredAt(LocalDateTime faceRegisteredAt) { this.faceRegisteredAt = faceRegisteredAt; }

    public Boolean getPasswordChanged() { return passwordChanged; }
    public void setPasswordChanged(Boolean passwordChanged) { this.passwordChanged = passwordChanged; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}