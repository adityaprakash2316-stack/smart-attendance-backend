package com.smart.attendance.controller;

import com.smart.attendance.model.MeshPeerLog;
import com.smart.attendance.service.MeshPeerLogService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/mesh-peer-logs")
public class MeshPeerLogController {

    private final MeshPeerLogService meshPeerLogService;

    public MeshPeerLogController(MeshPeerLogService meshPeerLogService) {
        this.meshPeerLogService = meshPeerLogService;
    }

    @GetMapping
    public List<MeshPeerLog> list() {
        return meshPeerLogService.findAll();
    }

    @PostMapping
    public MeshPeerLog create(@RequestBody MeshPeerLog body) {
        return meshPeerLogService.save(body);
    }
}