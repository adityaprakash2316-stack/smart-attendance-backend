package com.smart.attendance.repository;

import com.smart.attendance.model.Teacher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    // --- Lookup by unique fields ---
    Optional<Teacher> findByEmail(String email);
    Optional<Teacher> findByTeacherCode(String teacherCode);

    // --- Existence checks ---
    boolean existsByEmail(String email);
    boolean existsByTeacherCode(String teacherCode);
}