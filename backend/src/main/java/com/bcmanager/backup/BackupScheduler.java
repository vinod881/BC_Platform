package com.bcmanager.backup;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BackupScheduler {

    private final BackupService backupService;

    public BackupScheduler(BackupService backupService) {
        this.backupService = backupService;
    }

    @Scheduled(cron = "${app.backup.cron}", zone = "${app.scheduler.zone}")
    public void nightly() {
        backupService.runScheduled();
    }
}
