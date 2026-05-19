package com.smart.attendance.service;

import com.smart.attendance.model.QrSession;
import com.smart.attendance.repository.QrSessionRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class QrSessionService {

    private final QrSessionRepository qrSessionRepository;

    public QrSessionService(QrSessionRepository qrSessionRepository) {
        this.qrSessionRepository = qrSessionRepository;
    }

    public QrSession generateQr(Long sessionId) {
        // Deactivate any existing QR for this session
        qrSessionRepository.findBySessionId(sessionId)
            .ifPresent(existing -> {
                existing.setActive(false);
                qrSessionRepository.save(existing);
            });

        QrSession qr = new QrSession();
        qr.setSessionId(sessionId);
        qr.setToken(UUID.randomUUID().toString());
        qr.setExpiresAt(LocalDateTime.now().plusMinutes(10)); // 10 min expiry
        qr.setActive(true);
        return qrSessionRepository.save(qr);
    }

    public Optional<QrSession> findByToken(String token) {
        return qrSessionRepository.findByToken(token);
    }

    public boolean isValid(String token) {
        return qrSessionRepository.findByToken(token)
            .map(qr -> qr.isActive() && qr.getExpiresAt().isAfter(LocalDateTime.now()))
            .orElse(false);
    }

    public void deactivate(Long id) {
        qrSessionRepository.findById(id).ifPresent(qr -> {
            qr.setActive(false);
            qrSessionRepository.save(qr);
        });
    }
}