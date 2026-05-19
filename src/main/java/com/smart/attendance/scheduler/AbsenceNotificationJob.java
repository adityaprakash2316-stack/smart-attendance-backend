package com.smart.attendance.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AbsenceNotificationJob {

    @Scheduled(cron = "0 0 8 * * MON-FRI")
    public void notifyAbsences() {
        // Wire attendance checks and EmailService when rules are defined
    }
}