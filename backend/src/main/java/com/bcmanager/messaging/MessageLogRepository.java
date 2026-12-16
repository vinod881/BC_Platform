package com.bcmanager.messaging;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageLogRepository extends JpaRepository<MessageLog, Long>, JpaSpecificationExecutor<MessageLog> {

    @Query("select m.dedupeKey from MessageLog m where m.dedupeKey in :keys")
    List<String> findExistingKeys(@Param("keys") Collection<String> keys);

    /** Messages waiting for an admin to send them from their own WhatsApp. */
    List<MessageLog> findByChannelAndProviderAndStatusOrderByGroupNameAscMemberNameAscIdAsc(
            Channel channel, String provider, MessageStatus status);

    /** Messages ready to go out, oldest first. A message stuck in SENDING for too long (crash) is picked up again. */
    @Query("select m from MessageLog m where (m.status = com.bcmanager.messaging.MessageStatus.QUEUED and m.nextAttemptAt <= :now) "
            + "or (m.status = com.bcmanager.messaging.MessageStatus.SENDING and m.lockedAt < :stale) "
            + "order by m.nextAttemptAt asc, m.id asc")
    List<MessageLog> findDispatchable(@Param("now") Instant now, @Param("stale") Instant stale, Pageable pageable);


}
