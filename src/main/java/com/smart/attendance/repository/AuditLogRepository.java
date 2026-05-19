package com.smart.attendance.repository;

import com.smart.attendance.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findByStudentIdOrderByCreatedAtDesc(Long studentId);
    List<AuditLog> findAllByOrderByCreatedAtDesc();
}