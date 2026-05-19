// ─── TeacherRepository.java ──────────────────────────────────────────────────
package com.smart.attendance.repository;

import com.smart.attendance.model.Teacher;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {
    Optional<Teacher> findByEmail(String email);
    Optional<Teacher> findByTeacherCode(String teacherCode);
    boolean existsByTeacherCode(String teacherCode);
    boolean existsByEmail(String email);
}