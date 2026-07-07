package com.smart.attendance.repository;

import com.smart.attendance.model.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    // ── Basic finders ──────────────────────────────────────────────────────

    List<Attendance> findByStudentId(Long studentId);
    List<Attendance> findBySessionId(Long sessionId);
    List<Attendance> findBySubject(String subject);
    List<Attendance> findByDate(LocalDate date);
    List<Attendance> findByDateBetween(LocalDate startDate, LocalDate endDate);

    List<Attendance> findByStudentIdAndSubject(Long studentId, String subject);
    List<Attendance> findByStudentIdAndDate(Long studentId, LocalDate date);
    List<Attendance> findByStudentIdAndDateAndSubject(Long studentId, LocalDate date, String subject);

    /** Returns a student's full attendance history, newest check-in first. */
    List<Attendance> findByStudentIdOrderByCheckedInAtDesc(Long studentId);

    /** Returns all records flagged as fraudulent — used by the fraud panel. */
    List<Attendance> findByFlaggedForFraudTrue();

    Optional<Attendance> findBySessionIdAndStudentId(Long sessionId, Long studentId);

    // ── Session queries ────────────────────────────────────────────────────

    /**
     * Total students who have ANY record for this session
     * (TEMP_PRESENT + PRESENT + FLAGGED — used for "total enrolled" count).
     */
    @Query("SELECT COUNT(a) FROM Attendance a WHERE a.sessionId = :sessionId")
    long countBySessionId(@Param("sessionId") Long sessionId);

    /**
     * Students confirmed PRESENT (heartbeat completed) for this session.
     * This is what teacher dashboard should show as the "present" count.
     */
    @Query("SELECT COUNT(a) FROM Attendance a WHERE a.sessionId = :sessionId AND a.finalStatus = 'PRESENT'")
    long countPresentBySessionId(@Param("sessionId") Long sessionId);

    /**
     * Students still in TEMP_PRESENT (checked in, heartbeat not yet done).
     * Teacher sees these as "pending" — not yet confirmed present.
     */
    @Query("SELECT COUNT(a) FROM Attendance a WHERE a.sessionId = :sessionId AND a.finalStatus = 'TEMP_PRESENT'")
    long countTempPresentBySessionId(@Param("sessionId") Long sessionId);

    /**
     * Students whose check-in was flagged (trust 50–74, heartbeat incomplete).
     */
    @Query("SELECT COUNT(a) FROM Attendance a WHERE a.sessionId = :sessionId AND a.finalStatus = 'FLAGGED'")
    long countFlaggedBySessionId(@Param("sessionId") Long sessionId);

    @Query("SELECT COUNT(DISTINCT a.sessionId) FROM Attendance a WHERE a.sessionId IS NOT NULL")
    long countDistinctSessions();

    @Query("SELECT a FROM Attendance a WHERE a.sessionId = :sessionId ORDER BY a.studentName ASC")
    List<Attendance> findBySessionIdOrderByStudentName(@Param("sessionId") Long sessionId);

    // ── Date range for a student ───────────────────────────────────────────

    @Query("SELECT a FROM Attendance a WHERE a.studentId = :studentId AND a.date BETWEEN :startDate AND :endDate")
    List<Attendance> findByStudentIdAndDateBetween(
            @Param("studentId") Long studentId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    // ── Subject attendance percentage ──────────────────────────────────────

    @Query("SELECT DISTINCT a.subject FROM Attendance a WHERE a.studentId = :studentId AND a.subject IS NOT NULL")
    List<String> findDistinctSubjectsByStudentId(@Param("studentId") Long studentId);

    /**
     * Counts sessions that should count as PRESENT for percentage purposes.
     * Includes finalStatus = 'PRESENT' only — TEMP_PRESENT does NOT count yet.
     *
     * NOTE: TEMP_PRESENT records are excluded intentionally.
     * Once heartbeat completes and finalStatus is upgraded to PRESENT,
     * those will appear here automatically.
     */
    @Query("""
           SELECT COUNT(a) FROM Attendance a
           WHERE a.studentId = :studentId
             AND a.subject   = :subject
             AND a.finalStatus = 'PRESENT'
           """)
    long countPresentByStudentIdAndSubject(
            @Param("studentId") Long studentId,
            @Param("subject")   String subject);

    /**
     * Total sessions for percentage denominator.
     * Counts ALL records except pure ABSENT ones — so TEMP_PRESENT counts
     * as "attended" for denominator purposes (student at least showed up).
     *
     * Change the filter if you want ABSENT to also count in denominator.
     */
    @Query("""
           SELECT COUNT(a) FROM Attendance a
           WHERE a.studentId = :studentId
             AND a.subject   = :subject
           """)
    long countTotalByStudentIdAndSubject(
            @Param("studentId") Long studentId,
            @Param("subject")   String subject);

    // ── Anti-proxy helpers ─────────────────────────────────────────────────

    @Query("SELECT COUNT(a) FROM Attendance a WHERE a.sessionId = :sessionId AND a.lateSubmission = true")
    long countLateSubmissions(@Param("sessionId") Long sessionId);

    @Query("SELECT COUNT(a) FROM Attendance a WHERE a.sessionId = :sessionId AND a.ipMismatch = true")
    long countIpMismatches(@Param("sessionId") Long sessionId);

    @Query("SELECT a.studentId FROM Attendance a WHERE a.sessionId = :sessionId")
    List<Long> findStudentIdsBySessionId(@Param("sessionId") Long sessionId);
}