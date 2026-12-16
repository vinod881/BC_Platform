package com.bcmanager.messaging;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobRunRepository extends JpaRepository<JobRun, Long> {

    Optional<JobRun> findByJobNameAndRunDate(String jobName, LocalDate runDate);
}
