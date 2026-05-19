package com.smart.attendance.repository;

import com.smart.attendance.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @Query("SELECT m FROM Message m WHERE m.broadcast = true OR m.toStudentId = ?1 ORDER BY m.timestamp DESC")
    List<Message> findByStudentId(Long studentId);

    List<Message> findByBroadcastTrueOrderByTimestampDesc();
}