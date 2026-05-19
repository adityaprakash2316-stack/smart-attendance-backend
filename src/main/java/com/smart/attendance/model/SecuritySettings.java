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

    @Column(nullable = false)
    private int totalWifiPeersNeeded = 3;       // min WiFi peers student must see

    @Column(nullable = false)
    private int meshPeerCountNeeded = 2;        // min mesh/BT peers required

    @Column(nullable = false)
    private int totalHearTimeNeeded = 10;       // seconds student must "hear" beacon

    @Column(nullable = false)
    private String updatedBy = "system";        // email of last editor

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}