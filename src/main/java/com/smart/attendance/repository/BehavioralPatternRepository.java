package com.smart.attendance.repository;

import com.smart.attendance.model.BehavioralPattern;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BehavioralPatternRepository extends JpaRepository<BehavioralPattern, Long> {

    Optional<BehavioralPattern> findByStudentId(Long studentId);

    /** Students whose suspicion level is above the given threshold */
    List<BehavioralPattern> findBySuspicionLevelGreaterThanEqualOrderBySuspicionLevelDesc(int threshold);

    /** Students with high recent flag counts */
    List<BehavioralPattern> findByRecentFlagsGreaterThanEqual(int minFlags);
}