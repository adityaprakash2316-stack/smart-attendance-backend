package com.smart.attendance.repository;

import com.smart.attendance.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface StudentRepository extends JpaRepository<Student, Long> {

    // --- Lookup by unique fields ---
    Optional<Student> findByEmail(String email);
    Optional<Student> findByStudentCode(String studentCode);
    Optional<Student> findByDeviceFingerprint(String deviceFingerprint);

    // --- Existence checks ---
    boolean existsByEmail(String email);
    boolean existsByStudentCode(String studentCode);

    // --- Face recognition ---
    List<Student> findByFaceRegisteredTrue();
}