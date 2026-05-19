package com.smart.attendance.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class SecuritySettingsDto {

    @Min(value = 1, message = "WiFi peers needed must be at least 1")
    private int totalWifiPeersNeeded;

    @Min(value = 1, message = "Mesh peer count must be at least 1")
    private int meshPeerCountNeeded;

    @Min(value = 1, message = "Hear time must be at least 1 second")
    private int totalHearTimeNeeded;
}