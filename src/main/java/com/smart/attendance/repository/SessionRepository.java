package com.smart.attendance.repository;

import com.smart.attendance.model.Session;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SessionRepository extends JpaRepository<Session, Long> {

    // ── Active session lookups ─────────────────────────────────────────────
    // Prefer the boolean-free variants — no risk of accidentally passing false
    List<Session> findByActiveTrue();
    List<Session> findByActiveFalse();                    // for audit/history views

    // ── Teacher-scoped ─────────────────────────────────────────────────────
    List<Session> findByTeacherId(String teacherId);
    List<Session> findByTeacherIdAndActiveTrue(String teacherId);

    // ── Batch-scoped ───────────────────────────────────────────────────────
    List<Session> findByBatch(String batch);
    List<Session> findByBatchAndActiveTrue(String batch);

    // ── Combined ───────────────────────────────────────────────────────────
    List<Session> findByTeacherIdAndBatchAndActiveTrue(String teacherId, String batch);
}