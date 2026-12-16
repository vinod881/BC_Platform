package com.bcmanager.collection;

import com.bcmanager.group.BcGroup;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.group.GroupStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Automatic next-month creation. Runs once at start-up (to catch up after downtime) and every night.
 * Each BC is handled on its own so one failure never blocks the others.
 */
@Component
public class CollectionMaintenance {

    private static final Logger log = LoggerFactory.getLogger(CollectionMaintenance.class);

    private final GroupRepository groupRepository;
    private final CollectionService collectionService;
    private final Clock clock;

    public CollectionMaintenance(GroupRepository groupRepository, CollectionService collectionService, Clock clock) {
        this.groupRepository = groupRepository;
        this.collectionService = collectionService;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        run();
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "${app.scheduler.zone}")
    public void nightly() {
        run();
    }

    public void run() {
        // Looking one day ahead makes the next month appear on the last day of the month, before a BC held on the 1st.
        YearMonth upTo = YearMonth.from(LocalDate.now(clock).plusDays(1));
        for (BcGroup group : groupRepository.findByStatusOrderByNameAsc(GroupStatus.ACTIVE)) {
            try {
                int created = collectionService.ensureCollectionsUpTo(group.getId(), upTo);
                if (created > 0) {
                    log.info("Created {} new month(s) for BC '{}'.", created, group.getName());
                }
            } catch (RuntimeException ex) {
                log.error("Could not create months for BC '{}'.", group.getName(), ex);
            }
        }
        try {
            collectionService.lockPastMonths();
        } catch (RuntimeException ex) {
            log.error("Could not lock finished months.", ex);
        }
    }
}
