package com.bcmanager.auth;

import com.bcmanager.admin.RefreshTokenRepository;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(TokenCleanupJob.class);

    private final RefreshTokenRepository repository;
    private final Clock clock;

    public TokenCleanupJob(RefreshTokenRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Scheduled(cron = "0 15 3 * * *", zone = "${app.scheduler.zone}")
    @Transactional
    public void deleteExpired() {
        int removed = repository.deleteExpired(clock.instant().minus(1, ChronoUnit.DAYS));
        if (removed > 0) {
            log.info("Removed {} expired refresh tokens.", removed);
        }
    }
}
