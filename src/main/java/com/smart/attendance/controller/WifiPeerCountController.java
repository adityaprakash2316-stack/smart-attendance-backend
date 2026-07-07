package com.smart.attendance.controller;

import com.smart.attendance.model.MeshPeerLog;
import com.smart.attendance.repository.MeshPeerLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DB-backed fallback for WiFi subnet peer counting.
 *
 * NOTE: The primary WiFi peer path is now:
 *   GET /attendance/session/{sessionId}/wifi-peers (AttendanceController)
 * which counts students by attendance status — more reliable than subnet scanning.
 *
 * This controller remains as a secondary/debug endpoint at:
 *   POST /mesh/wifi/peers/count
 *
 * It is NOT called by the frontend during normal check-in.
 * It can be used for:
 *   - Debugging subnet peer detection
 *   - Historical mesh peer data queries
 *   - Admin tooling
 *
 * FIXES applied:
 *   1. NPE guard — sessionId/studentId/localIp are validated before use.
 *      Previously a missing field caused NullPointerException on .toString().
 *   2. Variable shadowing — renamed local variable from `log` to `peerLog`
 *      to avoid shadowing the SLF4J Logger field `log`.
 *   3. Stopped writing dummy MeshPeerLog entries with peersDetected=0
 *      when localIp is missing — previously polluted the DB with useless rows.
 *   4. Window extended to 5 minutes (was 60 seconds) to match realistic
 *      class check-in spread where students arrive over several minutes.
 */
@RestController
@RequestMapping("/mesh/wifi/peers")
public class WifiPeerCountController {

    private static final Logger log = LoggerFactory.getLogger(WifiPeerCountController.class);

    // Window for counting "active" peers — 5 minutes covers normal check-in spread
    private static final int PEER_WINDOW_SECONDS = 300;

    private final MeshPeerLogRepository meshPeerLogRepository;

    public WifiPeerCountController(MeshPeerLogRepository meshPeerLogRepository) {
        this.meshPeerLogRepository = meshPeerLogRepository;
    }

    @PostMapping("/count")
    public ResponseEntity<Map<String, Object>> countPeers(
            @RequestBody Map<String, Object> body) {

        // FIX 1: NPE guard — validate required fields before calling .toString()
        Object sessionIdRaw = body.get("sessionId");
        Object studentIdRaw = body.get("studentId");
        if (sessionIdRaw == null || studentIdRaw == null) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "sessionId and studentId are required"
            ));
        }

        Long   sessionId;
        Long   studentId;
        try {
            sessionId = Long.valueOf(sessionIdRaw.toString());
            studentId = Long.valueOf(studentIdRaw.toString());
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "sessionId and studentId must be numeric"
            ));
        }

        String localIp = body.getOrDefault("localIp", "").toString().trim();
        String subnet  = body.getOrDefault("subnet",  "").toString().trim();

        // Derive /24 subnet from localIp if not explicitly provided
        if (subnet.isBlank() && !localIp.isBlank()) {
            String[] parts = localIp.split("\\.");
            if (parts.length >= 3) {
                subnet = parts[0] + "." + parts[1] + "." + parts[2];
            }
        }

        if (subnet.isBlank()) {
            log.warn("WiFi peer count skipped — no subnet derivable from localIp='{}' session={}",
                localIp, sessionId);
            return ResponseEntity.ok(Map.of(
                "sessionId",     sessionId,
                "studentId",     studentId,
                "peersOnSubnet", 0,
                "reason",        "No subnet could be derived from localIp"
            ));
        }

        // FIX 3: Only persist a MeshPeerLog entry when we have a valid localIp.
        // Previously a row with localIp="" was saved every call, polluting the table.
        if (!localIp.isBlank()) {
            // FIX 2: renamed from `log` to `peerLog` — `log` is the SLF4J Logger above.
            // Using `log` here would shadow the Logger and cause a compile error
            // or silent misbehaviour depending on IDE/compiler settings.
            MeshPeerLog peerLog = new MeshPeerLog();
            peerLog.setStudentId(studentId);
            peerLog.setSessionId(sessionId);
            peerLog.setLocalIp(localIp);
            peerLog.setTimestamp(LocalDateTime.now());
            peerLog.setPeersDetected(0); // will be updated after count
            meshPeerLogRepository.save(peerLog);
        }

        // FIX 4: extended window from 60s to 300s (5 min) to cover realistic
        // class check-in spread — students don't all check in within 60 seconds.
        LocalDateTime since = LocalDateTime.now().minusSeconds(PEER_WINDOW_SECONDS);
        List<MeshPeerLog> recentLogs = meshPeerLogRepository.findBySessionId(sessionId);

        // subnet is e.g. "192.168.1" — add trailing dot for prefix match
        final String subnetPrefix = subnet + ".";

        long peersOnSubnet = recentLogs.stream()
            .filter(l -> l.getTimestamp() != null && l.getTimestamp().isAfter(since))
            .filter(l -> !l.getStudentId().equals(studentId))
            .filter(l -> l.getLocalIp() != null && l.getLocalIp().startsWith(subnetPrefix))
            .map(MeshPeerLog::getStudentId)
            .distinct()
            .count();

        log.debug("WiFi subnet peers — session={} subnet={} peers={}", sessionId, subnet, peersOnSubnet);

        return ResponseEntity.ok(Map.of(
            "sessionId",     sessionId,
            "studentId",     studentId,
            "subnet",        subnet,
            "peersOnSubnet", peersOnSubnet,
            "message",       peersOnSubnet >= 1
                ? peersOnSubnet + " classmate(s) on same WiFi subnet"
                : "No peers found on subnet yet"
        ));
    }
}