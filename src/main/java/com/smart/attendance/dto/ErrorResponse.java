package com.smart.attendance.dto;

import java.time.Instant;

public class ErrorResponse {

    private Instant timestamp = Instant.now();
    private String message;
    private String path;

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
}