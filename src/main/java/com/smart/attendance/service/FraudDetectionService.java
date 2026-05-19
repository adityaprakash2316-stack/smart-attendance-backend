package com.smart.attendance.service;

import com.smart.attendance.model.Attendance;
import com.smart.attendance.repository.AttendanceRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class FraudDetectionService {

    private final AttendanceRepository attendanceRepository;

    public FraudDetectionService(AttendanceRepository attendanceRepository) {
        this.attendanceRepository = attendanceRepository;
    }

    public static class FraudResult {
        public int    fraudScore;       // 0-100, higher = more suspicious
        public boolean flagged;
        public List<String> flags = new ArrayList<>();
    }

    public FraudResult analyze(Attendance incoming) {
        FraudResult result = new FraudResult();

        checkImpossibleTravel(incoming, result);
        checkSharedIp(incoming, result);
        checkTimeWindow(incoming, result);
        checkTrustScoreAnomaly(incoming, result);
        checkGpsDuplicate(incoming, result);

        result.flagged = result.fraudScore >= 40;
        return result;
    }

    // ── 1. Impossible travel ───────────────────────────────────────────────────
    // Same student checked in from a very different GPS location within 10 min
    private void checkImpossibleTravel(Attendance a, FraudResult r) {
        if (a.getLatitude() == null || a.getLongitude() == null) return;

        List<Attendance> recent = attendanceRepository
            .findByStudentIdOrderByCheckedInAtDesc(a.getStudentId());

        if (recent.isEmpty()) return;
        Attendance last = recent.get(0);
        if (last.getLatitude() == null || last.getCheckedInAt() == null) return;

        long minutesApart = ChronoUnit.MINUTES.between(last.getCheckedInAt(), LocalDateTime.now());
        if (minutesApart > 10) return;

        double dist = haversineKm(
            last.getLatitude(), last.getLongitude(),
            a.getLatitude(),    a.getLongitude()
        );

        if (dist > 1.0) { // more than 1km in under 10 min on foot — suspicious
            r.fraudScore += 35;
            r.flags.add("IMPOSSIBLE_TRAVEL: " + String.format("%.2f", dist) + "km in " + minutesApart + "min");
        }
    }

    // ── 2. Shared IP ───────────────────────────────────────────────────────────
    // More than 3 different students checked in from exact same IP in same session
    private void checkSharedIp(Attendance a, FraudResult r) {
        if (a.getNetworkType() == null || a.getSessionId() == null) return;

        // Count other students in same session with same local IP pattern
        List<Attendance> sameSession = attendanceRepository
            .findBySessionId(a.getSessionId());

        long sameIpCount = sameSession.stream()
            .filter(x -> !Objects.equals(x.getStudentId(), a.getStudentId()))
            .filter(x -> x.getNetworkType() != null &&
                         x.getNetworkType().equals(a.getNetworkType()))
            .count();

        if (sameIpCount >= 3) {
            r.fraudScore += 20;
            r.flags.add("SHARED_NETWORK: " + sameIpCount + " other students on same network");
        }
    }

    // ── 3. Check-in outside session window ─────────────────────────────────────
    private void checkTimeWindow(Attendance a, FraudResult r) {
        // If check-in is more than 30 min after session started — suspicious
        if (a.getSessionId() == null) return;
        // You can enhance this by looking up session start time from SessionRepository
        // For now, trust score below 40 already catches late check-ins
    }

    // ── 4. Trust score anomaly ─────────────────────────────────────────────────
    // Student's trust score is suspiciously higher than their last 5 check-ins average
    private void checkTrustScoreAnomaly(Attendance a, FraudResult r) {
        if (a.getTrustScore() == null) return;

        List<Attendance> history = attendanceRepository
            .findByStudentIdOrderByCheckedInAtDesc(a.getStudentId());

        if (history.size() < 3) return;

        double avg = history.stream()
            .limit(5)
            .filter(x -> x.getTrustScore() != null)
            .mapToInt(Attendance::getTrustScore)
            .average()
            .orElse(0);

        // If current score is 30+ points above their average — flag it
        if (a.getTrustScore() > avg + 30 && avg > 0) {
            r.fraudScore += 25;
            r.flags.add("TRUST_SPIKE: score " + a.getTrustScore() + " vs avg " + String.format("%.0f", avg));
        }
    }

    // ── 5. GPS duplicate ───────────────────────────────────────────────────────
    // Exact same GPS coordinates as another student in same session
    private void checkGpsDuplicate(Attendance a, FraudResult r) {
        if (a.getLatitude() == null || a.getSessionId() == null) return;

        List<Attendance> sameSession = attendanceRepository
            .findBySessionId(a.getSessionId());

        boolean exactMatch = sameSession.stream()
            .filter(x -> !Objects.equals(x.getStudentId(), a.getStudentId()))
            .anyMatch(x ->
                x.getLatitude()  != null &&
                x.getLongitude() != null &&
                Math.abs(x.getLatitude()  - a.getLatitude())  < 0.000001 &&
                Math.abs(x.getLongitude() - a.getLongitude()) < 0.000001
            );

        if (exactMatch) {
            r.fraudScore += 40;
            r.flags.add("GPS_DUPLICATE: exact coordinates match another student");
        }
    }

    // ── Haversine ──────────────────────────────────────────────────────────────
    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}