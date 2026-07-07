package com.smart.attendance.config;

import com.smart.attendance.websocket.VerificationWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Raw WebSocket config — used exclusively for Live Presence Verification.
 *
 * Kept separate from WebSocketConfig (STOMP) intentionally:
 * - STOMP (@EnableWebSocketMessageBroker) and raw WS (@EnableWebSocket)
 *   use different Spring infrastructure and must not share a config class.
 * - Spring supports both simultaneously in the same application with no conflict.
 *
 * Endpoint: /ws/verification
 *
 * Students connect as:
 *   ws://<host>/ws/verification?role=student&id=42&batch=CE-A
 *
 * Teachers connect as:
 *   ws://<host>/ws/verification?role=teacher&id=7
 */
@Configuration
@EnableWebSocket
public class VerificationWebSocketConfig implements WebSocketConfigurer {

    private final VerificationWebSocketHandler verificationHandler;

    public VerificationWebSocketConfig(VerificationWebSocketHandler verificationHandler) {
        this.verificationHandler = verificationHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry
            .addHandler(verificationHandler, "/ws/verification")
            .setAllowedOriginPatterns("*"); // tighten to your frontend URL in production
    }
}