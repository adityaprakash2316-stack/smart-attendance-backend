package com.smart.attendance.dto;

import jakarta.validation.constraints.Max;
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

    /**
     * Minimum trust score (0–100) a student must achieve to be marked PRESENT.
     * Students scoring below this but above FLAG_THRESHOLD are marked FLAGGED.
     * Defaults to 60 if not set.
     */
    @Min(value = 30, message = "Minimum trust score must be at least 30")
    @Max(value = 100, message = "Minimum trust score cannot exceed 100")
    private int minTrustScore = 60;
}