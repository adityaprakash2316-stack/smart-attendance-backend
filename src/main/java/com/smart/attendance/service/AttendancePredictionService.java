package com.smart.attendance.service;

import com.smart.attendance.model.Attendance;
import com.smart.attendance.model.Student;
import com.smart.attendance.repository.AttendanceRepository;
import com.smart.attendance.repository.StudentRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class AttendancePredictionService {

    private final AttendanceRepository attendanceRepository;
    private final StudentRepository    studentRepository;

    public AttendancePredictionService(
            AttendanceRepository attendanceRepository,
            StudentRepository studentRepository) {
        this.attendanceRepository = attendanceRepository;
        this.studentRepository    = studentRepository;
    }

    public static class StudentPrediction {
        public Long   studentId;
        public String studentName;
        public String batch;
        public int    currentPct;
        public int    predictedPct;
        public String riskLevel;    // "ON_TRACK" | "AT_RISK" | "CRITICAL"
        public String trend;        // "IMPROVING" | "DECLINING" | "STABLE"
        public int    sessionsLeft; // estimated
        public int    classesNeeded; // to reach 75%
    }

    public List<StudentPrediction> predictAll() {
        List<Student> students = studentRepository.findAll();
        List<StudentPrediction> predictions = new ArrayList<>();

        for (Student s : students) {
            List<Attendance> records = attendanceRepository
                .findByStudentIdOrderByCheckedInAtDesc(s.getId());

            if (records.isEmpty()) continue;

            StudentPrediction p = new StudentPrediction();
            p.studentId   = s.getId();
            p.studentName = s.getName();
            p.batch       = s.getBatch();

            int total   = records.size();
            int present = (int) records.stream()
                .filter(r -> "PRESENT".equals(r.getFinalStatus()) || "PRESENT".equals(r.getStatus()))
                .count();

            p.currentPct = total > 0 ? (present * 100 / total) : 0;

            // Linear regression on last 10 sessions (1=present, 0=absent)
            List<Attendance> recent = records.stream().limit(10).collect(Collectors.toList());
            Collections.reverse(recent); // chronological
            double slope = computeSlope(recent);

            // Estimate 20 sessions remaining in semester
            p.sessionsLeft = 20;
            double projectedPresent = present + (slope * p.sessionsLeft);
            double projectedTotal   = total + p.sessionsLeft;
            p.predictedPct = (int) Math.min(100, Math.max(0,
                (projectedPresent / projectedTotal) * 100));

            p.trend = slope > 0.05 ? "IMPROVING" : slope < -0.05 ? "DECLINING" : "STABLE";

            if (p.predictedPct >= 75)      p.riskLevel = "ON_TRACK";
            else if (p.predictedPct >= 60) p.riskLevel = "AT_RISK";
            else                           p.riskLevel = "CRITICAL";

            // How many consecutive classes needed to reach 75%
            if (p.currentPct < 75) {
                int needed = 0;
                int tempPresent = present;
                int tempTotal   = total;
                while (tempTotal > 0 && (tempPresent * 100 / tempTotal) < 75 && needed < 100) {
                    tempPresent++; tempTotal++; needed++;
                }
                p.classesNeeded = needed;
            } else {
                p.classesNeeded = 0;
            }

            predictions.add(p);
        }

        // Sort: CRITICAL first, then AT_RISK, then ON_TRACK
        predictions.sort(Comparator.comparingInt(p ->
            "CRITICAL".equals(p.riskLevel) ? 0 : "AT_RISK".equals(p.riskLevel) ? 1 : 2));

        return predictions;
    }

    private double computeSlope(List<Attendance> records) {
        int n = records.size();
        if (n < 2) return 0;
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        for (int i = 0; i < n; i++) {
            String status = records.get(i).getFinalStatus() != null
                ? records.get(i).getFinalStatus() : records.get(i).getStatus();
            double y = "PRESENT".equals(status) ? 1.0 : 0.0;
            sumX  += i; sumY += y; sumXY += i * y; sumX2 += i * i;
        }
        double denom = n * sumX2 - sumX * sumX;
        return denom == 0 ? 0 : (n * sumXY - sumX * sumY) / denom;
    }
}