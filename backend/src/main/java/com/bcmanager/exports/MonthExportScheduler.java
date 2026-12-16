package com.bcmanager.exports;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Catch-up: writes the Excel file for every locked month that does not have one (start-up and every night). */
@Component
public class MonthExportScheduler {

    private static final Logger log = LoggerFactory.getLogger(MonthExportScheduler.class);

    private final MonthExportService service;

    public MonthExportScheduler(MonthExportService service) {
        this.service = service;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        run();
    }

    @Scheduled(cron = "0 20 0 * * *", zone = "${app.scheduler.zone}")
    public void nightly() {
        run();
    }

    void run() {
        for (Long id : service.missingCollectionIds()) {
            try {
                service.generate(id);
            } catch (RuntimeException ex) {
                log.error("Could not create the Excel file for month {}.", id, ex);
            }
        }
    }
}
