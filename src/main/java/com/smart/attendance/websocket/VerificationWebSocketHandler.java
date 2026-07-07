package com.smart.attendance.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * WebSocket handler for live presence verification.
 *
 * Connection URL: ws://<host>/ws/verification?role=student&id=42&batch=CE-A
 *                 ws://<host>/ws/verification?role=teacher&id=7
 *
 * Message types sent FROM server:
 *
 *   → students:
 *     { "type": "VERIFICATION_START",
 *       "verificationSessionId": 1,
 *       "timeoutSeconds": 60,
 *       "subject": "DBMS",
 *       "teacherName": "Prof. Shah" }
 *
 *     { "type": "VERIFICATION_CLOSED",
 *       "verificationSessionId": 1 }
 *
 *   → teacher:
 *     { "type": "VERIFICATION_UPDATE",
 *       "verificationSessionId": 1,
 *       "studentId": 42,
 *       "studentName": "Ayushi",
 *       "status": "VERIFIED" | "FAILED",
 *       "verifiedCount": 5,
 *       "totalCount": 30 }
 *
 *     { "type": "VERIFICATION_CLOSED",
 *       "verificationSessionId": 1,
 *       "summary": { "verified": 28, "failed": 1, "timedOut": 1 } }
 */
@Component
public class VerificationWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper mapper = new ObjectMapper();

    // batch → list of student sessions
    private final Map<String, CopyOnWriteArrayList<WebSocketSession>> studentSessions
            = new ConcurrentHashMap<>();

    // teacherId → WebSocket session
    private final Map<String, WebSocketSession> teacherSessions
            = new ConcurrentHashMap<>();

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String role  = getParam(session, "role");
        String id    = getParam(session, "id");
        String batch = getParam(session, "batch");

        session.getAttributes().put("role",  role);
        session.getAttributes().put("id",    id);
        session.getAttributes().put("batch", batch);

        if ("teacher".equalsIgnoreCase(role) && id != null) {
            teacherSessions.put(id, session);
        } else if ("student".equalsIgnoreCase(role) && batch != null) {
            studentSessions.computeIfAbsent(batch, k -> new CopyOnWriteArrayList<>()).add(session);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String role  = (String) session.getAttributes().get("role");
        String id    = (String) session.getAttributes().get("id");
        String batch = (String) session.getAttributes().get("batch");

        if ("teacher".equalsIgnoreCase(role) && id != null) {
            teacherSessions.remove(id);
        } else if ("student".equalsIgnoreCase(role) && batch != null) {
            CopyOnWriteArrayList<WebSocketSession> list = studentSessions.get(batch);
            if (list != null) list.remove(session);
        }
    }

    // ── Broadcast helpers ─────────────────────────────────────────────────────

    /**
     * Notify all students in a batch that a verification has started.
     */
    public void notifyStudents(String batch, Map<String, Object> payload) {
        CopyOnWriteArrayList<WebSocketSession> sessions = studentSessions.get(batch);
        if (sessions == null) return;
        String json = toJson(payload);
        for (WebSocketSession s : sessions) {
            send(s, json);
        }
    }

    /**
     * Send a live update to the teacher (e.g. student just verified).
     */
    public void notifyTeacher(String teacherId, Map<String, Object> payload) {
        WebSocketSession session = teacherSessions.get(teacherId);
        if (session != null) {
            send(session, toJson(payload));
        }
    }

    /**
     * Notify both teacher and all students in batch that session is closed.
     */
    public void notifySessionClosed(String teacherId, String batch, Map<String, Object> payload) {
        notifyStudents(batch, payload);
        notifyTeacher(teacherId, payload);
    }

    // ── Utilities ─────────────────────────────────────────────────────────────

    private void send(WebSocketSession session, String json) {
        try {
            if (session.isOpen()) {
                session.sendMessage(new TextMessage(json));
            }
        } catch (IOException e) {
            // Session may have closed concurrently — safe to ignore
        }
    }

    private String toJson(Object obj) {
        try {
            return mapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String getParam(WebSocketSession session, String key) {
        String query = session.getUri() != null ? session.getUri().getQuery() : null;
        if (query == null) return null;
        for (String part : query.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equals(key)) return kv[1];
        }
        return null;
    }
}