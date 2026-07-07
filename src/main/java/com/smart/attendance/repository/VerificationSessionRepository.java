package com.smart.attendance.repository;

import com.smart.attendance.model.VerificationSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationSessionRepository extends JpaRepository<VerificationSession, Long> {

    /** Active verification session for a given attendance session */
    Optional<VerificationSession> findBySessionIdAndStatus(Long sessionId, String status);

    /** All active sessions that have passed their expiry time (for the scheduler) */
    @Query("SELECT v FROM VerificationSession v WHERE v.status = 'ACTIVE' AND v.expiresAt <= :now")
    List<VerificationSession> findExpiredActiveSessions(LocalDateTime now);

    /** All verifications for a given attendance session */
    List<VerificationSession> findBySessionIdOrderByCreatedAtDesc(Long sessionId);
}