package com.smart.attendance.service;

import com.smart.attendance.model.AuditLog;
import com.smart.attendance.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public AuditLog log(Long studentId, String studentName, String action, String details) {
        AuditLog log = new AuditLog();
        log.setStudentId(studentId);
        log.setStudentName(studentName);
        log.setAction(action);
        log.setDetails(details);
        log.setCreatedAt(LocalDateTime.now());
        return auditLogRepository.save(log);
    }

    public List<AuditLog> getAll() {
        return auditLogRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<AuditLog> getByStudent(Long studentId) {
        return auditLogRepository.findByStudentIdOrderByCreatedAtDesc(studentId);
    }
}