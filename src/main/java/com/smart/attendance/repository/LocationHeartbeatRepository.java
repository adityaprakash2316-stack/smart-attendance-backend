// src/main/java/com/smart/attendance/repository/LocationHeartbeatRepository.java
package com.smart.attendance.repository;

import com.smart.attendance.model.LocationHeartbeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface LocationHeartbeatRepository extends JpaRepository<LocationHeartbeat, Long> {

    /** All heartbeats for a student in a session, newest first. */
    List<LocationHeartbeat> findBySessionIdAndStudentIdOrderByPingedAtDesc(
            Long sessionId, Long studentId);

    /** Most recent heartbeat for a student in a session. */
    Optional<LocationHeartbeat> findTopBySessionIdAndStudentIdOrderByPingedAtDesc(
            Long sessionId, Long studentId);

    /** All heartbeats for a session (for teacher dashboard overview). */
    List<LocationHeartbeat> findBySessionIdOrderByPingedAtDesc(Long sessionId);

    /**
     * Heartbeats that are OUT or GPS_OFF and newer than a given time —
     * used by the monitor to check how long the student has been away.
     */
    @Query("""
        SELECT h FROM LocationHeartbeat h
        WHERE h.sessionId  = :sessionId
          AND h.studentId  = :studentId
          AND h.status    IN ('OUT', 'GPS_OFF')
          AND h.pingedAt  >= :since
        ORDER BY h.pingedAt ASC
    """)
    List<LocationHeartbeat> findOutPingsSince(
            @Param("sessionId")  Long sessionId,
            @Param("studentId")  Long studentId,
            @Param("since")      LocalDateTime since);

    /**
     * Distinct students who have sent at least one heartbeat in the session.
     * Used by the scheduler to know which students to evaluate.
     */
    @Query("""
        SELECT DISTINCT h.studentId FROM LocationHeartbeat h
        WHERE h.sessionId = :sessionId
    """)
    List<Long> findDistinctStudentIdsBySessionId(@Param("sessionId") Long sessionId);

    /**
     * Most recent heartbeat per student across all active sessions —
     * used by the teacher's live map endpoint.
     */
    @Query("""
        SELECT h FROM LocationHeartbeat h
        WHERE h.sessionId = :sessionId
          AND h.pingedAt = (
              SELECT MAX(h2.pingedAt) FROM LocationHeartbeat h2
              WHERE h2.sessionId = h.sessionId
                AND h2.studentId = h.studentId
          )
    """)
    List<LocationHeartbeat> findLatestPerStudentForSession(@Param("sessionId") Long sessionId);

    /** Delete all heartbeats for a session (called when session ends). */
    void deleteBySessionId(Long sessionId);
}