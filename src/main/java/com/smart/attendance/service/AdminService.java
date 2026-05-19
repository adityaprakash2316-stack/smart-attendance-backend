package com.smart.attendance.service;

import com.smart.attendance.model.Admin;
import com.smart.attendance.repository.AdminRepository;
import com.smart.attendance.security.JwtUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AdminService {

    private final AdminRepository adminRepository;
    private final JwtUtils jwtUtils;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AdminService(AdminRepository adminRepository, JwtUtils jwtUtils) {
        this.adminRepository = adminRepository;
        this.jwtUtils = jwtUtils;
    }

    public Admin register(Admin admin) {
        if (adminRepository.existsByEmail(admin.getEmail())) {
            throw new IllegalArgumentException("Email already registered");
        }

        admin.setPassword(passwordEncoder.encode(admin.getPassword()));
        
        if (admin.getRole() == null) admin.setRole("ADMIN");
        if (admin.getStatus() == null) admin.setStatus("ACTIVE");

        return adminRepository.save(admin);
    }

    public Map<String, Object> login(String email, String password) {
        Admin admin = adminRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Admin not found"));

        if (!passwordEncoder.matches(password, admin.getPassword())) {
            throw new IllegalArgumentException("Invalid password");
        }

        String token = jwtUtils.generateToken(email, "ADMIN");

        return Map.of(
            "token", token,
            "id", admin.getId(),
            "name", admin.getName(),
            "email", admin.getEmail(),
            "adminCode", admin.getAdminCode(),
            "role", admin.getRole(),
            "department", admin.getDepartment()
        );
    }
}