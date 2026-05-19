package com.smart.attendance.controller;

import com.smart.attendance.model.MeshPeerLog;
import com.smart.attendance.service.MeshPeerLogService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/mesh")
@CrossOrigin(originPatterns = "*")
public class MeshController {

    private final MeshPeerLogService meshPeerLogService;
    private final ConcurrentHashMap<String, Long> heartbeatRegistry = new ConcurrentHashMap<>();

    public MeshController(MeshPeerLogService meshPeerLogService) {
        this.meshPeerLogService = meshPeerLogService;
    }

    private Long parseLong(Object val) {
        if (val == null) return null;
        try {
            String s = val.toString().trim();
            if (s.isEmpty() || s.equals("null") || s.equals("undefined")) return null;
            return Long.parseLong(s.split("\\.")[0]);
        } catch (Exception e) {
            return null;
        }
    }

    private int parseInt(Object val, int defaultVal) {
        if (val == null) return defaultVal;
        try {
            String s = val.toString().trim();
            if (s.isEmpty() || s.equals("null")) return defaultVal;
            return Integer.parseInt(s.split("\\.")[0]);
        } catch (Exception e) {
            return defaultVal;
        }
    }

    private String str(Object val) {
        if (val == null) return "";
        String s = val.toString().trim();
        return s.equals("null") || s.equals("undefined") ? "" : s;
    }

    // POST /mesh/peers/register
    @PostMapping("/peers/register")
    public ResponseEntity<?> registerPeer(@RequestBody Map<String, Object> body) {
        System.out.println("DEBUG mesh/peers/register: " + body);

        Long sessionId = parseLong(body.get("sessionId"));
        Long studentId = parseLong(body.get("studentId"));
        String localIp = str(body.get("localIp"));

        if (sessionId == null || studentId == null) {
            return ResponseEntity.badRequest().body(
                Map.of("error", "sessionId and studentId are required",
                       "received", body.toString()));
        }

        String key = sessionId + ":" + studentId;
        heartbeatRegistry.put(key, System.currentTimeMillis());

        try {
            MeshPeerLog log = new MeshPeerLog();
            log.setSessionId(sessionId);
            log.setStudentId(studentId);
            log.setStudentName(str(body.get("studentName")));
            log.setWifiSsid(str(body.get("wifiSsid")));
            log.setWifiBssid(str(body.get("wifiBssid")));
            log.setNetworkType(str(body.get("networkType")));
            log.setLocalIp(localIp);
            log.setPeersDetected(parseInt(body.get("peersDetected"), 0));
            log.setTimestamp(LocalDateTime.now());
            meshPeerLogService.save(log);
        } catch (Exception e) {
            System.out.println("WARN: Could not save MeshPeerLog: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of(
            "status", "registered",
            "sessionId", sessionId,
            "studentId", studentId,
            "subnetPeers", 0
        ));
    }

    // POST /mesh/peers/count
    @PostMapping("/peers/count")
    public ResponseEntity<?> getPeerCount(@RequestBody Map<String, Object> body) {
        System.out.println("DEBUG mesh/peers/count: " + body);

        Long sessionId = parseLong(body.get("sessionId"));
        Long studentId = parseLong(body.get("studentId"));

        if (sessionId == null || studentId == null) {
            return ResponseEntity.badRequest().body(
                Map.of("error", "sessionId and studentId are required",
                       "received", body.toString()));
        }

        long now = System.currentTimeMillis();
        long count = heartbeatRegistry.entrySet().stream()
                .filter(e -> e.getKey().startsWith(sessionId + ":"))
                .filter(e -> !e.getKey().equals(sessionId + ":" + studentId))
                .filter(e -> now - e.getValue() < 30_000)
                .count();

        return ResponseEntity.ok(Map.of(
            "count", count,
            "peersOnSubnet", count,   // frontend reads peersOnSubnet
            "sessionId", sessionId
        ));
    }

    // POST /mesh/validate
    @PostMapping("/validate")
    public ResponseEntity<?> validateMesh(@RequestBody Map<String, Object> body) {
        System.out.println("DEBUG mesh/validate: " + body);

        Long sessionId = parseLong(body.get("sessionId"));
        Long studentId = parseLong(body.get("studentId"));
        int wifiPeers  = parseInt(body.get("wifiPeers"), 0);
        String networkType = str(body.get("networkType"));

        long count = 0;
        if (sessionId != null && studentId != null) {
            long now = System.currentTimeMillis();
            count = heartbeatRegistry.entrySet().stream()
                    .filter(e -> e.getKey().startsWith(sessionId + ":"))
                    .filter(e -> !e.getKey().equals(sessionId + ":" + studentId))
                    .filter(e -> now - e.getValue() < 30_000)
                    .count();
        }

        long totalPeers = Math.max(count, wifiPeers);
        boolean meshVerified = totalPeers >= 1 || "wifi".equals(networkType);
        int trustScore = meshVerified ? 15 : 0;

        return ResponseEntity.ok(Map.of(
            "valid", meshVerified,
            "meshVerified", meshVerified,
            "peerCount", totalPeers,
            "trustScore", trustScore,
            "reason", meshVerified ? "Mesh verified" : "No peers detected"
        ));
    }

    // POST /mesh/heartbeat
    @PostMapping("/heartbeat")
    public ResponseEntity<?> heartbeat(@RequestBody Map<String, Object> body) {
        System.out.println("DEBUG mesh/heartbeat: " + body);

        Long sessionId = parseLong(body.get("sessionId"));
        Long studentId = parseLong(body.get("studentId"));

        if (sessionId == null || studentId == null) {
            return ResponseEntity.badRequest().body(
                Map.of("error", "sessionId and studentId are required",
                       "received", body.toString()));
        }

        String key = sessionId + ":" + studentId;
        heartbeatRegistry.put(key, System.currentTimeMillis());

        long now = System.currentTimeMillis();
        long subnetPeers = heartbeatRegistry.entrySet().stream()
                .filter(e -> e.getKey().startsWith(sessionId + ":"))
                .filter(e -> !e.getKey().equals(key))
                .filter(e -> now - e.getValue() < 30_000)
                .count();

        return ResponseEntity.ok(Map.of(
            "status", "ok",
            "timestamp", now,
            "subnetPeers", subnetPeers   // frontend reads subnetPeers
        ));
    }
}