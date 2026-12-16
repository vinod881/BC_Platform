package com.bcmanager.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);

    private final NotificationService notificationService;

    public NotificationScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "0 0 7 * * *", zone = "${app.scheduler.zone}")
    public void daily() {
        try {
            int created = notificationService.generate();
            log.info("Daily reminders created: {}", created);
        } catch (RuntimeException ex) {
            log.error("Could not create the daily reminders.", ex);
        }
    }
}
