package com.smart.attendance.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smart.attendance.dto.FraudInvestigationResponse;
import com.smart.attendance.model.*;
import com.smart.attendance.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;
import java.util.stream.Collectors;

/**
 * ╔══════════════════════════════════════════════════════════════════════╗
 * ║                  AI FRAUD INVESTIGATION AGENT                        ║
 * ║                                                                        ║
 * ║  Triggered on a flagged attendance record. Instead of leaving the     ║
 * ║  teacher/admin to interpret raw fraud flags on their own, this        ║
 * ║  service gathers evidence from ACROSS the system —                    ║
 * ║                                                                        ║
 * ║   • Neural Trust Core signal breakdown for this check-in              ║
 * ║   • The student's recent trust/fraud history (drift over time)        ║
 * ║   • Their learned behavioral profile (BehavioralPatternService)       ║
 * ║   • Mesh/WiFi peer correlation with OTHER students in the same        ║
 * ║     session (proxy-attendance rings share networks/peers)             ║
 * ║   • Their recent audit trail                                          ║
 * ║                                                                        ║
 * ║  ...and asks an LLM (Groq) to reason over all of it together and      ║
 * ║  produce a grounded verdict + recommended next step, instead of a     ║
 * ║  bare numeric score.                                                   ║
 * ╚══════════════════════════════════════════════════════════════════════╝
 */
@Service
public class FraudInvestigationService {

    @Value("${groq.api.key}")
    private String groqApiKey;

    private static final String GROQ_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String MODEL = "llama-3.3-70b-versatile";

    private final AttendanceRepository attendanceRepository;
    private final BehavioralPatternRepository behavioralPatternRepository;
    private final MeshPeerLogRepository meshPeerLogRepository;
    private final AuditLogRepository auditLogRepository;
    private final FraudInvestigationRepository fraudInvestigationRepository;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public FraudInvestigationService(
            AttendanceRepository attendanceRepository,
            BehavioralPatternRepository behavioralPatternRepository,
            MeshPeerLogRepository meshPeerLogRepository,
            AuditLogRepository auditLogRepository,
            FraudInvestigationRepository fraudInvestigationRepository) {
        this.attendanceRepository = attendanceRepository;
        this.behavioralPatternRepository = behavioralPatternRepository;
        this.meshPeerLogRepository = meshPeerLogRepository;
        this.auditLogRepository = auditLogRepository;
        this.fraudInvestigationRepository = fraudInvestigationRepository;
    }

    // ══════════════════════════════════════════════════════════════════
    // PUBLIC ENTRY POINT
    // ══════════════════════════════════════════════════════════════════

    public FraudInvestigationResponse investigate(Long attendanceId) {
        Attendance target = attendanceRepository.findById(attendanceId)
                .orElseThrow(() -> new IllegalArgumentException("Attendance record not found: " + attendanceId));

        Map<String, Object> context = buildEvidenceContext(target);

        String prompt;
        try {
            prompt = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(context);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize investigation context: " + e.getMessage(), e);
        }

        String rawModelReply = callGroq(prompt);
        Verdict verdict = parseVerdict(rawModelReply);

        FraudInvestigation saved = persist(target, verdict);
        return toResponse(saved);
    }

    public Optional<FraudInvestigationResponse> getStored(Long attendanceId) {
        return fraudInvestigationRepository.findByAttendanceId(attendanceId).map(this::toResponse);
    }

    public List<FraudInvestigationResponse> getAll() {
        return fraudInvestigationRepository.findAllByOrderByInvestigatedAtDesc()
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════════════
    // EVIDENCE GATHERING
    // ══════════════════════════════════════════════════════════════════

    private Map<String, Object> buildEvidenceContext(Attendance target) {
        Long studentId = target.getStudentId();
        Long sessionId = target.getSessionId();

        // ── 1. The flagged check-in itself, including full signal breakdown ──
        Map<String, Object> flaggedCheckIn = new LinkedHashMap<>();
        flaggedCheckIn.put("date", String.valueOf(target.getDate()));
        flaggedCheckIn.put("checkedInAt", String.valueOf(target.getCheckedInAt()));
        flaggedCheckIn.put("subject", target.getSubject());
        flaggedCheckIn.put("batch", target.getBatch());
        flaggedCheckIn.put("trustScore", target.getTrustScore());
        flaggedCheckIn.put("trustLevel", target.getTrustLevel());
        flaggedCheckIn.put("fraudScore", target.getFraudScore());
        flaggedCheckIn.put("fraudFlags", target.getFraudFlags());
        flaggedCheckIn.put("insideGeofence", target.isInsideGeofence());
        flaggedCheckIn.put("onCollegeWifi", target.isOnWifi());
        flaggedCheckIn.put("wifiPeersDetected", target.getWifiPeers());
        flaggedCheckIn.put("bluetoothMeshPeersDetected", target.getMeshPeers());
        flaggedCheckIn.put("averageWifiRssi", target.getAverageRssi());
        flaggedCheckIn.put("faceLivenessVerified", target.isLivenessVerified());
        flaggedCheckIn.put("ipMismatch", target.isIpMismatch());
        flaggedCheckIn.put("lateSubmission", target.isLateSubmission());
        flaggedCheckIn.put("scoreManipulationDetected", target.isScoreManipulated());

        Map<String, Object> signalBreakdown = new LinkedHashMap<>();
        signalBreakdown.put("spatialAnchor_GPS_geofence_max27", target.getSpatialAnchorScore());
        signalBreakdown.put("networkLink_collegeWifiMatch_max20", target.getNetworkLinkScore());
        signalBreakdown.put("signalGhosts_wifiPeersSeen_max15", target.getSignalGhostsScore());
        signalBreakdown.put("meshPulse_bluetoothPeers_max15", target.getMeshPulseScore());
        signalBreakdown.put("signalPurity_wifiRssiStrength_max10", target.getSignalPurityScore());
        signalBreakdown.put("biometricGhost_faceLiveness_max8", target.getBiometricGhostScore());
        signalBreakdown.put("patternShadow_behavioralConsistency_max5", target.getPatternShadowScore());
        flaggedCheckIn.put("trustSignalBreakdown", signalBreakdown);

        // ── 2. Student's recent history (drift over time) ──
        List<Attendance> history = attendanceRepository.findByStudentIdOrderByCheckedInAtDesc(studentId);
        List<Map<String, Object>> recentHistory = history.stream()
                .filter(a -> !Objects.equals(a.getId(), target.getId()))
                .limit(8)
                .map(a -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("date", String.valueOf(a.getDate()));
                    m.put("subject", a.getSubject());
                    m.put("trustScore", a.getTrustScore());
                    m.put("fraudScore", a.getFraudScore());
                    m.put("flaggedForFraud", a.isFlaggedForFraud());
                    m.put("insideGeofence", a.isInsideGeofence());
                    m.put("onCollegeWifi", a.isOnWifi());
                    return m;
                })
                .collect(Collectors.toList());

        // ── 3. Learned behavioral profile ──
        Map<String, Object> behavioralProfile;
        Optional<BehavioralPattern> patternOpt = behavioralPatternRepository.findByStudentId(studentId);
        if (patternOpt.isPresent()) {
            BehavioralPattern p = patternOpt.get();
            behavioralProfile = new LinkedHashMap<>();
            behavioralProfile.put("checkInsLearnedFrom", p.getCheckInCount());
            behavioralProfile.put("avgTrustScore", p.getAvgTrustScore());
            behavioralProfile.put("wifiConsistencyPct", p.getWifiConsistencyPct());
            behavioralProfile.put("geofenceConsistencyPct", p.getGeofenceConsistencyPct());
            behavioralProfile.put("accumulatedSuspicionLevel_0to100", p.getSuspicionLevel());
            behavioralProfile.put("flagsInLast10Sessions", p.getRecentFlags());
        } else {
            behavioralProfile = Map.of("note", "No behavioral history on file yet for this student.");
        }

        // ── 4. Mesh/WiFi peer signals for this exact check-in ──
        List<MeshPeerLog> meshLogs = sessionId != null
                ? meshPeerLogRepository.findBySessionIdAndStudentId(sessionId, studentId)
                : List.of();
        List<Map<String, Object>> meshSignals = meshLogs.stream().map(m -> {
            Map<String, Object> mm = new LinkedHashMap<>();
            mm.put("wifiPeersDetected", m.getWifiPeersDetected());
            mm.put("bluetoothPeersDetected", m.getPeersDetected());
            mm.put("bssidMatchesCollegeWifi", m.isBssidMatch());
            mm.put("wifiBssid", m.getWifiBssid());
            mm.put("networkType", m.getNetworkType());
            return mm;
        }).collect(Collectors.toList());

        // ── 5. Cross-student correlation within the same session ──
        Map<String, Object> sessionCorrelation = new LinkedHashMap<>();
        if (sessionId != null) {
            List<Attendance> sessionRecords = attendanceRepository.findBySessionId(sessionId);

            List<String> otherFlaggedNames = sessionRecords.stream()
                    .filter(a -> !Objects.equals(a.getStudentId(), studentId))
                    .filter(Attendance::isFlaggedForFraud)
                    .map(Attendance::getStudentName)
                    .distinct()
                    .collect(Collectors.toList());
            sessionCorrelation.put("otherFlaggedStudentsInSameSession", otherFlaggedNames);

            if (!meshLogs.isEmpty() && meshLogs.get(0).getWifiBssid() != null) {
                List<String> sameBssidStudents = meshPeerLogRepository
                        .findBySessionIdAndBssid(sessionId, meshLogs.get(0).getWifiBssid())
                        .stream()
                        .filter(m -> !Objects.equals(m.getStudentId(), studentId))
                        .map(MeshPeerLog::getStudentName)
                        .distinct()
                        .collect(Collectors.toList());
                sessionCorrelation.put("otherStudentsOnSameWifiNetwork", sameBssidStudents);
            } else {
                sessionCorrelation.put("otherStudentsOnSameWifiNetwork", List.of());
            }
        } else {
            sessionCorrelation.put("note", "No session ID on this record; cross-student correlation unavailable.");
        }

        // ── 6. Recent audit trail ──
        List<Map<String, Object>> auditTrail = auditLogRepository
                .findByStudentIdOrderByCreatedAtDesc(studentId)
                .stream().limit(5)
                .map(a -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("action", a.getAction());
                    m.put("details", a.getDetails());
                    m.put("at", String.valueOf(a.getCreatedAt()));
                    return m;
                })
                .collect(Collectors.toList());

        // ── Assemble ──
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("flaggedCheckIn", flaggedCheckIn);
        context.put("studentRecentHistory_newestFirst", recentHistory);
        context.put("studentBehavioralProfile", behavioralProfile);
        context.put("meshWifiSignalsForThisCheckIn", meshSignals);
        context.put("sameSessionCorrelation", sessionCorrelation);
        context.put("recentAuditTrail", auditTrail);
        return context;
    }

    // ══════════════════════════════════════════════════════════════════
    // LLM CALL
    // ══════════════════════════════════════════════════════════════════

    private static final String SYSTEM_INSTRUCTIONS = """
            You are a fraud-investigation analyst for a college attendance system that uses a \
            multi-signal "Neural Trust Core" (GPS geofencing, college WiFi matching, WiFi/Bluetooth \
            peer detection, RSSI signal strength, face-liveness verification, and learned behavioral \
            consistency) plus rule-based fraud flags (impossible travel, shared network, GPS duplicate, \
            trust-score spikes).

            You will receive a JSON evidence bundle for ONE flagged check-in: its full signal breakdown, \
            the student's recent history, their learned behavioral profile, mesh/WiFi peer data, \
            correlation with other students in the same session, and their recent audit trail.

            Reason across ALL of this evidence together the way a human investigator would, rather than \
            reacting to any single flag in isolation. Distinguish between:
              - genuine proxy attendance or GPS/network spoofing (multiple independent signals agree),
              - a technical false positive (e.g. one weak signal, otherwise clean and consistent history),
              - borderline behavior that has an innocent explanation (e.g. arriving late once, weak WiFi \
                near a building edge).

            Respond with ONLY a single JSON object — no markdown, no code fences, no extra commentary — \
            in exactly this shape:
            {
              "riskVerdict": "CLEAR" | "LOW_CONCERN" | "SUSPICIOUS" | "HIGH_RISK",
              "confidence": <integer 0-100>,
              "reasoning": "<2-4 sentences citing the specific evidence that drove this verdict>",
              "recommendedAction": "<one concrete next step for the teacher or admin>",
              "keyEvidence": ["<short phrase>", "<short phrase>", "... up to 5 items"]
            }
            """;

    private String callGroq(String contextJson) {
        if (groqApiKey == null || groqApiKey.trim().isEmpty()) {
            throw new RuntimeException("Groq API key is not configured on the server (groq.api.key).");
        }

        List<Map<String, String>> messages = List.of(
                Map.of("role", "system", "content", SYSTEM_INSTRUCTIONS),
                Map.of("role", "user", "content",
                        "Investigate this flagged check-in using the evidence below:\n\n" + contextJson)
        );

        Map<String, Object> body = Map.of(
                "model", MODEL,
                "max_tokens", 700,
                "temperature", 0.2,
                "messages", messages
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(groqApiKey);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<String> groqResponse = restTemplate.exchange(
                    GROQ_URL, HttpMethod.POST, request, String.class);

            JsonNode root = objectMapper.readTree(groqResponse.getBody());
            return root.path("choices").get(0).path("message").path("content").asText();
        } catch (Exception e) {
            throw new RuntimeException("Groq fraud-investigation call failed: " + e.getMessage(), e);
        }
    }

    // ══════════════════════════════════════════════════════════════════
    // PARSING
    // ══════════════════════════════════════════════════════════════════

    private static class Verdict {
        String riskVerdict = "SUSPICIOUS";
        int confidence = 50;
        String reasoning = "";
        String recommendedAction = "";
        List<String> keyEvidence = new ArrayList<>();
    }

    private Verdict parseVerdict(String rawReply) {
        String cleaned = rawReply == null ? "" : rawReply.trim();
        // Strip stray markdown code fences some models add despite instructions
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceAll("^```(json)?", "").replaceAll("```$", "").trim();
        }

        Verdict v = new Verdict();
        try {
            JsonNode node = objectMapper.readTree(cleaned);
            v.riskVerdict = node.path("riskVerdict").asText(v.riskVerdict).toUpperCase();
            v.confidence = node.path("confidence").asInt(v.confidence);
            v.reasoning = node.path("reasoning").asText(v.reasoning);
            v.recommendedAction = node.path("recommendedAction").asText(v.recommendedAction);
            if (node.has("keyEvidence") && node.path("keyEvidence").isArray()) {
                node.path("keyEvidence").forEach(e -> v.keyEvidence.add(e.asText()));
            }
        } catch (Exception e) {
            // Model didn't return clean JSON — fall back to surfacing the raw text
            // rather than silently failing the whole investigation.
            v.riskVerdict = "SUSPICIOUS";
            v.confidence = 0;
            v.reasoning = "AI response could not be parsed as structured data. Raw response: "
                    + (cleaned.length() > 500 ? cleaned.substring(0, 500) + "…" : cleaned);
            v.recommendedAction = "Review this check-in manually; automated analysis was inconclusive.";
        }
        return v;
    }

    // ══════════════════════════════════════════════════════════════════
    // PERSISTENCE
    // ══════════════════════════════════════════════════════════════════

    private FraudInvestigation persist(Attendance target, Verdict verdict) {
        FraudInvestigation record = fraudInvestigationRepository
                .findByAttendanceId(target.getId())
                .orElseGet(FraudInvestigation::new);

        record.setAttendanceId(target.getId());
        record.setStudentId(target.getStudentId());
        record.setStudentName(target.getStudentName());
        record.setSessionId(target.getSessionId());
        record.setRiskVerdict(verdict.riskVerdict);
        record.setConfidence(verdict.confidence);
        record.setReasoning(verdict.reasoning);
        record.setRecommendedAction(verdict.recommendedAction);
        record.setKeyEvidence(String.join(" || ", verdict.keyEvidence));
        record.setModelUsed(MODEL);

        return fraudInvestigationRepository.save(record);
    }

    private FraudInvestigationResponse toResponse(FraudInvestigation record) {
        FraudInvestigationResponse dto = new FraudInvestigationResponse();
        dto.setAttendanceId(record.getAttendanceId());
        dto.setStudentId(record.getStudentId());
        dto.setStudentName(record.getStudentName());
        dto.setSessionId(record.getSessionId());
        dto.setRiskVerdict(record.getRiskVerdict());
        dto.setConfidence(record.getConfidence());
        dto.setReasoning(record.getReasoning());
        dto.setRecommendedAction(record.getRecommendedAction());
        dto.setKeyEvidence(
                record.getKeyEvidence() == null || record.getKeyEvidence().isBlank()
                        ? List.of()
                        : Arrays.asList(record.getKeyEvidence().split("\\s*\\|\\|\\s*"))
        );
        dto.setModelUsed(record.getModelUsed());
        dto.setInvestigatedAt(record.getInvestigatedAt());
        return dto;
    }
}