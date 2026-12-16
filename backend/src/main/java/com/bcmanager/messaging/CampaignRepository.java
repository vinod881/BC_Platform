package com.bcmanager.messaging;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CampaignRepository extends JpaRepository<Campaign, Long> {

    List<Campaign> findByStateAndScheduledAtLessThanEqualOrderByScheduledAtAsc(Campaign.State state, Instant now);

    List<Campaign> findAllByOrderByScheduledAtDesc(org.springframework.data.domain.Pageable pageable);

    long countByState(Campaign.State state);
}
