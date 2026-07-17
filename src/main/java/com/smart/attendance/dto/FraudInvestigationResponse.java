package com.smart.attendance.dto;

import java.time.LocalDateTime;
import java.util.List;

public class FraudInvestigationResponse {

    private Long attendanceId;
    private Long studentId;
    private String studentName;
    private Long sessionId;

    private String riskVerdict;       // CLEAR | LOW_CONCERN | SUSPICIOUS | HIGH_RISK
    private int confidence;           // 0-100
    private String reasoning;
    private String recommendedAction;
    private List<String> keyEvidence;

    private String modelUsed;
    private LocalDateTime investigatedAt;

    public Long getAttendanceId() { return attendanceId; }
    public void setAttendanceId(Long attendanceId) { this.attendanceId = attendanceId; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public String getRiskVerdict() { return riskVerdict; }
    public void setRiskVerdict(String riskVerdict) { this.riskVerdict = riskVerdict; }

    public int getConfidence() { return confidence; }
    public void setConfidence(int confidence) { this.confidence = confidence; }

    public String getReasoning() { return reasoning; }
    public void setReasoning(String reasoning) { this.reasoning = reasoning; }

    public String getRecommendedAction() { return recommendedAction; }
    public void setRecommendedAction(String recommendedAction) { this.recommendedAction = recommendedAction; }

    public List<String> getKeyEvidence() { return keyEvidence; }
    public void setKeyEvidence(List<String> keyEvidence) { this.keyEvidence = keyEvidence; }

    public String getModelUsed() { return modelUsed; }
    public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }

    public LocalDateTime getInvestigatedAt() { return investigatedAt; }
    public void setInvestigatedAt(LocalDateTime investigatedAt) { this.investigatedAt = investigatedAt; }
}