package com.smart.attendance.service;

import org.springframework.stereotype.Service;

@Service
public class ConnectionService {

    public boolean probeReachable(String host, int port) {
        return host != null && !host.isBlank();
    }
}