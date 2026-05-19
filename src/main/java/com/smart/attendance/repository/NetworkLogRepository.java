package com.smart.attendance.repository;

import com.smart.attendance.model.NetworkLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NetworkLogRepository extends JpaRepository<NetworkLog, Long> {
}