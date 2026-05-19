package com.smart.attendance.controller;

import com.smart.attendance.model.QrSession;
import com.smart.attendance.service.QrSessionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/qr")
public class QrSessionController {

    private final QrSessionService qrSessionService;

    public QrSessionController(QrSessionService qrSessionService) {
        this.qrSessionService = qrSessionService;
    }

    // Teacher generates a QR token for an active session
    @PostMapping("/generate/{sessionId}")
    public ResponseEntity<?> generate(@PathVariable Long sessionId) {
        try {
            QrSession qr = qrSessionService.generateQr(sessionId);
            return ResponseEntity.ok(Map.of(
                "token",     qr.getToken(),
                "sessionId", qr.getSessionId(),
                "expiresAt", qr.getExpiresAt().toString(),
                "active",    qr.isActive()
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                .body(Map.of("error", e.getMessage()));
        }
    }

    // Student scans QR — validate token and return sessionId
    @GetMapping("/validate/{token}")
    public ResponseEntity<?> validate(@PathVariable String token) {
        return qrSessionService.findByToken(token)
            .map(qr -> {
                boolean valid = qr.isActive()
                    && qr.getExpiresAt().isAfter(java.time.LocalDateTime.now());
                if (!valid) {
                    return ResponseEntity.ok(Map.of(
                        "valid",     false,
                        "reason",    "QR code expired or inactive"
                    ));
                }
                return ResponseEntity.ok(Map.of(
                    "valid",     true,
                    "sessionId", qr.getSessionId(),
                    "token",     qr.getToken(),
                    "expiresAt", qr.getExpiresAt().toString()
                ));
            })
            .orElse(ResponseEntity.ok(Map.of(
                "valid",  false,
                "reason", "QR token not found"
            )));
    }

    // Teacher deactivates a QR token (e.g. session ended)
    @PutMapping("/deactivate/{id}")
    public ResponseEntity<?> deactivate(@PathVariable Long id) {
        qrSessionService.deactivate(id);
        return ResponseEntity.ok(Map.of("deactivated", true));
    }
}