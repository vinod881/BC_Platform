package com.bcmanager.office;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WinnerPayoutRepository extends JpaRepository<WinnerPayout, Long> {

    Optional<WinnerPayout> findByWinnerId(Long winnerId);
}
