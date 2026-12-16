package com.bcmanager.exports;

import com.bcmanager.collection.MonthCompletedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Writes the Excel file as soon as a month has been locked and the change is saved. A failure never undoes the lock. */
@Component
public class MonthExportListener {

    private static final Logger log = LoggerFactory.getLogger(MonthExportListener.class);

    private final MonthExportService service;

    public MonthExportListener(MonthExportService service) {
        this.service = service;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onMonthCompleted(MonthCompletedEvent event) {
        try {
            service.generate(event.collectionId());
        } catch (RuntimeException ex) {
            log.error("The Excel file for month {} could not be created. It will be retried tonight.", event.collectionId(), ex);
        }
    }
}
