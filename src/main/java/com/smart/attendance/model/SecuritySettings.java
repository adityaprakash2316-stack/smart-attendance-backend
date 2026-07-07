package com.smart.attendance.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "security_settings")
public class SecuritySettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ←←← ADD THIS FIELD
    @Column(nullable = false)
    private int minTrustScore = 60;

    @Column(nullable = false)
    private int totalWifiPeersNeeded = 3;

    @Column(nullable = false)
    private int meshPeerCountNeeded = 2;

    @Column(nullable = false)
    private int totalHearTimeNeeded = 10;

    @Column(nullable = false)
    private String updatedBy = "system";

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}