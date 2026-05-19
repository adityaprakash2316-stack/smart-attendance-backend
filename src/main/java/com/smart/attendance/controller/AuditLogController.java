package com.smart.attendance.controller;

import com.smart.attendance.model.AuditLog;
import com.smart.attendance.service.AuditLogService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/audit-logs")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping
    public List<AuditLog> getAll() {
        return auditLogService.getAll();
    }

    @GetMapping("/student/{studentId}")
    public List<AuditLog> getByStudent(@PathVariable Long studentId) {
        return auditLogService.getByStudent(studentId);
    }

    @PostMapping
    public ResponseEntity<?> log(@RequestBody Map<String, String> body) {
        AuditLog saved = auditLogService.log(
            Long.valueOf(body.getOrDefault("studentId", "0")),
            body.getOrDefault("studentName", ""),
            body.getOrDefault("action", ""),
            body.getOrDefault("details", "")
        );
        return ResponseEntity.ok(saved);
    }
}