package com.bcmanager.messaging;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** The filters of the history and dashboard screens, shared by the list, the statistics and the Excel export. */
public final class MessageLogSpecs {

    private MessageLogSpecs() {
    }

    public static Specification<MessageLog> filter(Instant from, Instant to, Long groupId, Long memberId, MessageType type,
                                                   MessageStatus status, Channel channel, String q) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (from != null) {
                ps.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                ps.add(cb.lessThan(root.get("createdAt"), to));
            }
            if (groupId != null) {
                ps.add(cb.equal(root.get("groupId"), groupId));
            }
            if (memberId != null) {
                ps.add(cb.equal(root.get("memberId"), memberId));
            }
            if (type != null) {
                ps.add(cb.equal(root.get("messageType"), type));
            }
            if (status != null) {
                ps.add(cb.equal(root.get("status"), status));
            }
            if (channel != null) {
                ps.add(cb.equal(root.get("channel"), channel));
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase(java.util.Locale.ENGLISH).replace("%", "").replace("_", "") + "%";
                ps.add(cb.or(cb.like(cb.lower(root.get("memberName")), like), cb.like(cb.lower(root.get("phone")), like),
                        cb.like(cb.lower(root.get("email")), like)));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }
}
