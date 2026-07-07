package com.smart.attendance.repository;

import com.smart.attendance.model.VerificationResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationResponseRepository extends JpaRepository<VerificationResponse, Long> {

    List<VerificationResponse> findByVerificationSessionId(Long verificationSessionId);

    Optional<VerificationResponse> findByVerificationSessionIdAndStudentId(
            Long verificationSessionId, Long studentId);

    // Changed from int to long to match service usage
    long countByVerificationSessionIdAndStatus(Long verificationSessionId, String status);
}