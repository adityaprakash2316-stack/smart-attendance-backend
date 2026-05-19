package com.smart.attendance.controller;

import com.smart.attendance.dto.SecuritySettingsDto;
import com.smart.attendance.model.SecuritySettings;
import com.smart.attendance.service.SecuritySettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/security-settings")
@RequiredArgsConstructor
public class SecuritySettingsController {

    private final SecuritySettingsService service;

    /** GET /api/security-settings — teacher & admin */
    @GetMapping
    public ResponseEntity<SecuritySettings> getSettings() {
        return ResponseEntity.ok(service.getSettings());
    }

    /** PUT /api/security-settings — teacher & admin */
    @PutMapping
    public ResponseEntity<SecuritySettings> updateSettings(
            @Valid @RequestBody SecuritySettingsDto dto,
            Authentication auth) {

        String editorEmail = auth != null ? auth.getName() : "unknown";
        return ResponseEntity.ok(service.updateSettings(dto, editorEmail));
    }
}