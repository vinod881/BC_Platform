package com.bcmanager.messaging;

import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.common.web.PageResponse;
import com.bcmanager.messaging.dto.ChannelStatus;
import com.bcmanager.messaging.dto.MessageLogResponse;
import com.bcmanager.messaging.dto.MessagingStats;
import com.bcmanager.messaging.dto.MessagingStatus;
import com.bcmanager.report.ExcelRenderer;
import com.bcmanager.report.ReportFile;
import com.bcmanager.report.TabularReport;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read side of the notification history: the list, the dashboard numbers, the Excel export and channel status. */
@Service
public class MessagingQueryService {

    private static final int EXPORT_LIMIT = 50_000;

    @PersistenceContext
    private EntityManager em;

    private final MessageLogRepository repository;
    private final CampaignRepository campaigns;
    private final ChannelRouter router;
    private final MessagingSettings settings;
    private final JobRunService jobs;
    private final MessageDispatcher dispatcher;
    private final Clock clock;

    public MessagingQueryService(MessageLogRepository repository, CampaignRepository campaigns, ChannelRouter router,
                                 MessagingSettings settings, JobRunService jobs, MessageDispatcher dispatcher, Clock clock) {
        this.repository = repository;
        this.campaigns = campaigns;
        this.router = router;
        this.settings = settings;
        this.jobs = jobs;
        this.dispatcher = dispatcher;
        this.clock = clock;
    }

    public record Filter(LocalDate from, LocalDate to, Long groupId, Long memberId, MessageType type, MessageStatus status,
                         Channel channel, String q) {
        Specification<MessageLog> spec(ZoneId zone) {
            Instant start = from == null ? null : from.atStartOfDay(zone).toInstant();
            Instant end = to == null ? null : to.plusDays(1).atStartOfDay(zone).toInstant();
            return MessageLogSpecs.filter(start, end, groupId, memberId, type, status, channel, q);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<MessageLogResponse> history(Filter filter, int page, int size) {
        Pageable pageable = PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<MessageLog> result = repository.findAll(filter.spec(settings.zone()), pageable);
        return PageResponse.of(result, MessagingQueryService::toResponse);
    }

    @Transactional(readOnly = true)
    public MessagingStats stats(Filter filter) {
        Specification<MessageLog> base = filter.spec(settings.zone());
        long sent = repository.count(base.and(status(MessageStatus.SENT)));
        long delivered = repository.count(base.and(status(MessageStatus.DELIVERED)));
        long failed = repository.count(base.and(status(MessageStatus.FAILED)));
        long pending = repository.count(base.and(status(MessageStatus.QUEUED))) + repository.count(base.and(status(MessageStatus.SENDING)));
        long total = sent + delivered + failed + pending;
        return new MessagingStats(total, sent + delivered, delivered, failed, pending, retries(base),
                campaigns.countByState(Campaign.State.SCHEDULED));
    }

    private static Specification<MessageLog> status(MessageStatus s) {
        return (root, query, cb) -> cb.equal(root.get("status"), s);
    }

    private long retries(Specification<MessageLog> spec) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> q = cb.createQuery(Long.class);
        Root<MessageLog> root = q.from(MessageLog.class);
        q.select(cb.coalesce(cb.sumAsLong(root.<Integer>get("retries")), 0L));
        q.where(spec.toPredicate(root, q, cb));
        Long value = em.createQuery(q).getSingleResult();
        return value == null ? 0 : value;
    }

    /** Gives a failed message a fresh set of attempts. */
    @Transactional
    public MessageLogResponse retry(Long id) {
        MessageLog m = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Message", id));
        if (m.getStatus() != MessageStatus.FAILED) {
            throw new BusinessRuleException("Only a failed message can be sent again.");
        }
        m.setStatus(MessageStatus.QUEUED);
        m.setRetries(0);
        m.setMaxRetries(settings.retryCount());
        m.setNextAttemptAt(Instant.now(clock));
        m.setErrorMessage(null);
        MessageLog saved = repository.save(m);
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        dispatcher.kick();
                    }
                });
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ReportFile export(Filter filter) {
        Pageable pageable = PageRequest.of(0, EXPORT_LIMIT, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<MessageLog> page = repository.findAll(filter.spec(settings.zone()), pageable);
        ZoneId zone = settings.zone();
        List<List<Object>> rows = new ArrayList<>();
        for (MessageLog m : page.getContent()) {
            rows.add(Arrays.asList(java.time.LocalDateTime.ofInstant(m.getCreatedAt(), zone).toString().replace('T', ' '),
                    m.getMessageType().name(), m.getChannel().name(), m.getMemberName(), m.getPhone(), m.getEmail(),
                    m.getGroupName(), m.getStatus().name(), m.getRetries(), m.getProvider(),
                    m.getSentAt() == null ? null : java.time.LocalDateTime.ofInstant(m.getSentAt(), zone).toString().replace('T', ' '),
                    m.getCreatedBy(), m.getErrorMessage(), m.getMessage()));
        }
        String subtitle = page.getTotalElements() > EXPORT_LIMIT
                ? "First " + EXPORT_LIMIT + " of " + page.getTotalElements() + " messages"
                : page.getTotalElements() + " messages";
        TabularReport report = new TabularReport("Notifications", "Notification history", subtitle,
                List.of("Created", "Type", "Channel", "Member", "Phone", "Email", "BC", "Status", "Retries", "Provider",
                        "Sent", "Created by", "Error", "Message"), rows, null);
        return new ReportFile("notification-history-" + LocalDate.now(clock) + ".xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ExcelRenderer.render(List.of(report)));
    }

    @Transactional(readOnly = true)
    public MessagingStatus status() {
        List<ChannelStatus> channels = new ArrayList<>();
        for (Channel channel : Channel.values()) {
            var sender = router.find(channel);
            channels.add(new ChannelStatus(channel, settings.enabled(channel), sender.map(ChannelSender::providerId).orElse(null),
                    sender.map(ChannelSender::isConfigured).orElse(false),
                    sender.map(ChannelSender::configurationHint).orElse("No provider is available for this channel."),
                    router.providerIds(channel)));
        }
        LocalDate today = LocalDate.now(clock.withZone(settings.zone()));
        var run = jobs.find(MessagingScheduler.DAILY_JOB, today);
        return new MessagingStatus(channels, settings.zone().getId(), settings.reminderTime().toString(),
                run.map(JobRun::getRunDate).orElse(null), run.map(JobRun::getStatus).orElse(null), run.map(JobRun::getDetails).orElse(null));
    }

    static MessageLogResponse toResponse(MessageLog m) {
        return new MessageLogResponse(m.getId(), m.getMessageType(), m.getChannel(), m.getProvider(), m.getMemberId(),
                m.getMemberName(), m.getPhone(), m.getEmail(), m.getGroupId(), m.getGroupName(), m.getLanguage(),
                m.getSubject(), m.getMessage(), m.getStatus(), m.getRetries(), m.getMaxRetries(), m.getSentAt(),
                m.getCreatedAt(), m.getErrorMessage(), m.getCreatedBy());
    }
}
