package com.smart.attendance.repository;

import com.smart.attendance.model.FraudInvestigation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudInvestigationRepository extends JpaRepository<FraudInvestigation, Long> {

    Optional<FraudInvestigation> findByAttendanceId(Long attendanceId);

    List<FraudInvestigation> findAllByOrderByInvestigatedAtDesc();

    List<FraudInvestigation> findByStudentIdOrderByInvestigatedAtDesc(Long studentId);

    List<FraudInvestigation> findByRiskVerdictOrderByInvestigatedAtDesc(String riskVerdict);
}