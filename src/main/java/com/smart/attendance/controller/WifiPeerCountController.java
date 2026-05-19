package com.smart.attendance.controller;

import com.smart.attendance.model.MeshPeerLog;
import com.smart.attendance.repository.MeshPeerLogRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DB-backed fallback for peer counting.
 *
 * The primary peer-counting path uses the in-memory SESSION_PEERS store
 * in MeshPeerLogController (faster, no DB round-trip).
 *
 * This endpoint provides a DB-backed secondary count that is useful when:
 *   - The JVM restarted and lost in-memory state
 *   - You want historical peer data
 *
 * Frontend calls /mesh/peers/register and /mesh/peers/count on
 * MeshPeerLogController, NOT this endpoint.
 * This controller is available at /mesh/wifi/peers/count as a fallback.
 */
@RestController
@RequestMapping("/mesh/wifi/peers")
public class WifiPeerCountController {

    private final MeshPeerLogRepository meshPeerLogRepository;

    public WifiPeerCountController(MeshPeerLogRepository meshPeerLogRepository) {
        this.meshPeerLogRepository = meshPeerLogRepository;
    }

    @PostMapping("/count")
    public ResponseEntity<Map<String, Object>> countPeers(
            @RequestBody Map<String, Object> body) {

        Long   sessionId = Long.valueOf(body.get("sessionId").toString());
        Long   studentId = Long.valueOf(body.get("studentId").toString());
        String localIp   = body.getOrDefault("localIp",  "").toString().trim();
        String subnet    = body.getOrDefault("subnet",   "").toString().trim();

        // Derive /24 subnet from localIp if not explicitly provided
        if (subnet.isBlank() && !localIp.isBlank()) {
            String[] parts = localIp.split("\\.");
            if (parts.length >= 3) {
                subnet = parts[0] + "." + parts[1] + "." + parts[2];
            }
        }

        if (subnet.isBlank()) {
            return ResponseEntity.ok(Map.of(
                "peersOnSubnet", 0,
                "reason",        "No subnet could be derived from localIp"
            ));
        }

        // Save this student's entry so future queries include them
        MeshPeerLog log = new MeshPeerLog();
        log.setStudentId(studentId);
        log.setSessionId(sessionId);
        log.setLocalIp(localIp);
        log.setTimestamp(LocalDateTime.now());
        log.setPeersDetected(0);
        meshPeerLogRepository.save(log);

        // Count distinct students on same /24 subnet in last 60s
        // FIX: subnet is "192.168.1" (no dot), so we check startsWith("192.168.1.")
        LocalDateTime since = LocalDateTime.now().minusSeconds(60);
        List<MeshPeerLog> recentLogs = meshPeerLogRepository.findBySessionId(sessionId);

        final String subnetPrefix = subnet + "."; // e.g. "192.168.1."

        long peersOnSubnet = recentLogs.stream()
            .filter(l -> l.getTimestamp() != null && l.getTimestamp().isAfter(since))
            .filter(l -> !l.getStudentId().equals(studentId))
            .filter(l -> l.getLocalIp() != null && l.getLocalIp().startsWith(subnetPrefix))
            .map(MeshPeerLog::getStudentId)
            .distinct()
            .count();

        return ResponseEntity.ok(Map.of(
            "sessionId",     sessionId,
            "studentId",     studentId,
            "subnet",        subnet,
            "peersOnSubnet", peersOnSubnet,
            "message", peersOnSubnet >= 1
                    ? peersOnSubnet + " classmate(s) on same WiFi subnet"
                    : "No peers found on subnet yet"
        ));
    }
}