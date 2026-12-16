package com.bcmanager.messaging;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Drives the automatic notifications.
 * <ul>
 *   <li>Every minute it checks whether the reminder time (settings, default 09:00 in the notification time zone) has
 *       passed today and, if the daily plan has not run for today yet, runs it. Because it checks "has passed" and not
 *       "is exactly now", a server that was off at 09:00 still sends the reminders when it starts.</li>
 *   <li>At 00:01 it adds the late fines, before the 00:05 job that locks past months.</li>
 *   <li>Every minute it also sends the greetings and broadcasts whose time has come.</li>
 * </ul>
 */
@Component
public class MessagingScheduler {

    static final String DAILY_JOB = "daily-notifications";

    private static final Logger log = LoggerFactory.getLogger(MessagingScheduler.class);

    private final ReminderPlanner planner;
    private final FineService fines;
    private final CampaignService campaigns;
    private final JobRunService jobs;
    private final MessagingSettings settings;
    private final Clock clock;
    private final AtomicBoolean busy = new AtomicBoolean(false);

    public MessagingScheduler(ReminderPlanner planner, FineService fines, CampaignService campaigns, JobRunService jobs,
                              MessagingSettings settings, Clock clock) {
        this.planner = planner;
        this.fines = fines;
        this.campaigns = campaigns;
        this.jobs = jobs;
        this.settings = settings;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        log.info("Scheduler started: reminders at {} ({}), fines at 00:01, campaigns every minute.", settings.reminderTime(), settings.zone());
        fineRun();
        tick();
    }

    @Scheduled(cron = "0 1 0 * * *", zone = "${app.scheduler.zone}")
    public void fineRun() {
        try {
            fines.applyDueFines(today());
        } catch (RuntimeException ex) {
            log.error("The fine run failed.", ex);
        }
    }

    @Scheduled(cron = "0 * * * * *", zone = "${app.scheduler.zone}")
    public void tick() {
        if (!busy.compareAndSet(false, true)) {
            return;
        }
        try {
            dailyIfDue();
            campaigns.processDue();
        } catch (RuntimeException ex) {
            log.error("The notification scheduler failed.", ex);
        } finally {
            busy.set(false);
        }
    }

    private void dailyIfDue() {
        ZonedDateTime now = ZonedDateTime.now(clock.withZone(settings.zone()));
        if (now.toLocalTime().isBefore(settings.reminderTime())) {
            return;
        }
        LocalDate today = now.toLocalDate();
        Instant at = now.toInstant();
        var run = jobs.begin(DAILY_JOB, today, at);
        if (run.isEmpty()) {
            return;
        }
        log.info("Scheduler started: daily notifications for {}", today);
        String summary;
        String status = "DONE";
        try {
            summary = planner.runFor(today);
            if (summary.contains("FAILED")) {
                status = "PARTIAL";
            }
        } catch (RuntimeException ex) {
            summary = "FAILED " + ex.getClass().getSimpleName() + ": " + ex.getMessage();
            status = "PARTIAL";
            log.error("The daily notification plan failed.", ex);
        }
        jobs.finish(run.get(), status, summary, Instant.now(clock));
        log.info("Scheduler completed: daily notifications for {} ({}) {}", today, status, summary);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(settings.zone()));
    }
}
