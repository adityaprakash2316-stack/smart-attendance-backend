package com.smart.attendance.controller;

import com.smart.attendance.model.NetworkLog;
import com.smart.attendance.service.NetworkLogService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/network-logs")
public class NetworkLogController {

    private final NetworkLogService networkLogService;

    public NetworkLogController(NetworkLogService networkLogService) {
        this.networkLogService = networkLogService;
    }

    @GetMapping
    public List<NetworkLog> list() {
        return networkLogService.findAll();
    }

    @PostMapping
    public NetworkLog create(@RequestBody NetworkLog body) {
        return networkLogService.save(body);
    }
}