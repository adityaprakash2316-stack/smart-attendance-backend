package com.smart.attendance.repository;

import com.smart.attendance.model.CorrectionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CorrectionRepository extends JpaRepository<CorrectionRequest, Long> {
    List<CorrectionRequest> findByStudentId(Long studentId);
    List<CorrectionRequest> findByStatus(String status);
    List<CorrectionRequest> findByStudentIdAndStatus(Long studentId, String status);
    List<CorrectionRequest> findAllByOrderByCreatedAtDesc();
}