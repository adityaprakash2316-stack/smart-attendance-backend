package com.smart.attendance.repository;

import com.smart.attendance.model.MeshPeerLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface MeshPeerLogRepository extends JpaRepository<MeshPeerLog, Long> {

    List<MeshPeerLog> findBySessionId(Long sessionId);
    List<MeshPeerLog> findByStudentId(Long studentId);
    List<MeshPeerLog> findBySessionIdAndStudentId(Long sessionId, Long studentId);

    @Query("SELECT COUNT(DISTINCT m.studentId) FROM MeshPeerLog m WHERE m.sessionId = ?1")
    long countUniqueStudentsInSession(Long sessionId);

    @Query("SELECT AVG(m.wifiPeersDetected) FROM MeshPeerLog m WHERE m.sessionId = ?1")
    Double avgWifiPeersInSession(Long sessionId);

    @Query("SELECT COUNT(DISTINCT m.studentId) FROM MeshPeerLog m WHERE m.sessionId = ?1 AND m.bssidMatch = true")
    long countBssidMatchedStudents(Long sessionId);

    @Query("SELECT COUNT(DISTINCT m.studentId) FROM MeshPeerLog m WHERE m.sessionId = ?1 AND m.wifiPeersDetected >= 1")
    long countStudentsWithWifiPeers(Long sessionId);

    @Query("SELECT m FROM MeshPeerLog m WHERE m.sessionId = ?1 AND m.wifiBssid = ?2")
    List<MeshPeerLog> findBySessionIdAndBssid(Long sessionId, String bssid);
}