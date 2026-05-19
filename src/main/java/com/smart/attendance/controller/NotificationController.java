// src/main/java/com/smart/attendance/controller/NotificationController.java
package com.smart.attendance.controller;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class NotificationController {

    private final SimpMessagingTemplate messagingTemplate;

    // ── Call this from any service to push a live notification to all clients ──
    public void sendNotification(String title, String message, String type) {
        messagingTemplate.convertAndSend(
            "/topic/notifications",
            Map.of(
                "title",   title,
                "message", message,
                "type",    type
            )
        );
    }

    // ── Optional REST endpoint to test notifications via HTTP ──
    @PostMapping("/api/notifications/send")
    public Map<String, String> sendTestNotification(@RequestBody Map<String, String> body) {
        String title   = body.getOrDefault("title",   "System Alert");
        String message = body.getOrDefault("message", "");
        String type    = body.getOrDefault("type",    "info");

        sendNotification(title, message, type);

        return Map.of("status", "sent", "title", title, "message", message);
    }
}