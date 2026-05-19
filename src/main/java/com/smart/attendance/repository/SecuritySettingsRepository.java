package com.smart.attendance.repository;

import com.smart.attendance.model.SecuritySettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SecuritySettingsRepository extends JpaRepository<SecuritySettings, Long> {
    // Always one row — we fetch by id=1
}