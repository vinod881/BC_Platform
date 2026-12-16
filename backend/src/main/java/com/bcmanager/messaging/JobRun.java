package com.bcmanager.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/** Records that a daily job finished for a date, so a restart never runs it twice and a late start still catches up. */
@Entity
@Table(name = "job_runs")
public class JobRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_name")
    private String jobName;

    private LocalDate runDate;
    private String status;
    private Instant startedAt;
    private Instant completedAt;
    private String details;

    public JobRun() {
    }

    public JobRun(String jobName, LocalDate runDate, Instant startedAt) {
        this.jobName = jobName;
        this.runDate = runDate;
        this.status = "RUNNING";
        this.startedAt = startedAt;
    }

    public void restart(Instant at) {
        this.status = "RUNNING";
        this.startedAt = at;
        this.completedAt = null;
        this.details = null;
    }

    public void finish(String status, String details, Instant at) {
        this.status = status;
        this.details = details == null ? null : (details.length() > 500 ? details.substring(0, 500) : details);
        this.completedAt = at;
    }

    public Long getId() { return id; }
    public String getJobName() { return jobName; }
    public LocalDate getRunDate() { return runDate; }
    public String getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public String getDetails() { return details; }
}
