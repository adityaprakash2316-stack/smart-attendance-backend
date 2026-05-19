package com.smart.attendance.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Enables @Async so EmailService.sendSessionSummaryEmail() runs on a
 * background thread and never blocks the HTTP response.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
    // Spring Boot auto-configures a SimpleAsyncTaskExecutor.
    // For production, define a custom ThreadPoolTaskExecutor bean here.
}