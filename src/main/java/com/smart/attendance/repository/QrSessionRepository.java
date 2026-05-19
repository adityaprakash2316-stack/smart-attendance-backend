package com.smart.attendance.repository;

import com.smart.attendance.model.QrSession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface QrSessionRepository extends JpaRepository<QrSession, Long> {
    Optional<QrSession> findByToken(String token);
    Optional<QrSession> findBySessionId(Long sessionId);
}