package com.smart.attendance.repository;

import com.smart.attendance.model.SecuritySettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface SecuritySettingsRepository extends JpaRepository<SecuritySettings, Long> {

    // This is what you need
    Optional<SecuritySettings> findTopByOrderByUpdatedAtDesc();
}