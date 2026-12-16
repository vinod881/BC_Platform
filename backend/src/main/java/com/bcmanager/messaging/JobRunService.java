package com.bcmanager.messaging;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Remembers which daily jobs already ran for which date. */
@Service
public class JobRunService {

    private static final Duration RUNNING_TIMEOUT = Duration.ofMinutes(60);
    private static final Duration PARTIAL_RETRY = Duration.ofMinutes(30);

    private final JobRunRepository repository;

    public JobRunService(JobRunRepository repository) {
        this.repository = repository;
    }

    /**
     * Starts the job for the date unless it already finished (or is running). A run that finished with a failed step is
     * tried again after 30 minutes. Returns the run id, or empty when there is nothing to do.
     */
    @Transactional
    public Optional<Long> begin(String job, LocalDate date, Instant now) {
        Optional<JobRun> existing = repository.findByJobNameAndRunDate(job, date);
        if (existing.isEmpty()) {
            return Optional.of(repository.save(new JobRun(job, date, now)).getId());
        }
        JobRun run = existing.get();
        boolean stuck = "RUNNING".equals(run.getStatus()) && run.getStartedAt().plus(RUNNING_TIMEOUT).isBefore(now);
        boolean retry = "PARTIAL".equals(run.getStatus()) && run.getCompletedAt() != null
                && run.getCompletedAt().plus(PARTIAL_RETRY).isBefore(now);
        if (stuck || retry) {
            run.restart(now);
            repository.save(run);
            return Optional.of(run.getId());
        }
        return Optional.empty();
    }

    @Transactional
    public void finish(Long id, String status, String details, Instant now) {
        repository.findById(id).ifPresent(run -> {
            run.finish(status, details, now);
            repository.save(run);
        });
    }

    @Transactional(readOnly = true)
    public Optional<JobRun> find(String job, LocalDate date) {
        return repository.findByJobNameAndRunDate(job, date);
    }
}
