package com.bcmanager.notification;

import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface NotificationRepository extends JpaRepository<Notification, Long>, JpaSpecificationExecutor<Notification> {

    @Override
    @EntityGraph(attributePaths = {"member", "bcGroup", "collection"})
    Page<Notification> findAll(Specification<Notification> spec, Pageable pageable);

    boolean existsByCollectionIdAndMemberIdAndKindAndNotificationDate(Long collectionId, Long memberId,
                                                                      NotificationKind kind, LocalDate date);

    long countByStatus(NotificationStatus status);
}
