package com.smart.attendance.service;

import com.smart.attendance.dto.SecuritySettingsDto;
import com.smart.attendance.model.SecuritySettings;
import com.smart.attendance.repository.SecuritySettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SecuritySettingsService {

    private final SecuritySettingsRepository repo;

    /**
     * Always returns the single settings row (id=1).
     * Creates it with defaults if it doesn't exist yet.
     */
    public SecuritySettings getSettings() {
        return repo.findById(1L).orElseGet(() -> {
            SecuritySettings defaults = new SecuritySettings();
            defaults.setId(1L);
            return repo.save(defaults);
        });
    }

    /**
     * Update settings — called by teacher or admin.
     * @param dto      new values
     * @param editorEmail  email of the teacher/admin making the change
     */
    public SecuritySettings updateSettings(SecuritySettingsDto dto, String editorEmail) {
        SecuritySettings settings = getSettings();
        settings.setTotalWifiPeersNeeded(dto.getTotalWifiPeersNeeded());
        settings.setMeshPeerCountNeeded(dto.getMeshPeerCountNeeded());
        settings.setTotalHearTimeNeeded(dto.getTotalHearTimeNeeded());
        settings.setUpdatedBy(editorEmail);
        settings.setUpdatedAt(LocalDateTime.now());
        return repo.save(settings);
    }
}