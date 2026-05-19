package com.smart.attendance.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/config")   // ✅ was /api/config — frontend calls /config/public
public class ConfigController {

    @Value("${app.name:Smart Attendance System}")
    private String appName;

    @Value("${app.version:1.0.0}")
    private String version;

    // GET /config/public  ← used by AdminSystemConfig.tsx
    @GetMapping("/public")
    public Map<String, Object> getPublicConfig() {
        return Map.of(
            "appName",        appName,
            "version",        version,
            "peerDetection",  true,
            "geofenceEnabled",true,
            "rssiEnabled",    true,
            "qrEnabled",      true
        );
    }

    // GET /config  ← generic fallback
    @GetMapping
    public Map<String, String> config() {
        return Map.of("appName", appName, "version", version);
    }
}