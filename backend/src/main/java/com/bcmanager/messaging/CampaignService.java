package com.bcmanager.messaging;

import com.bcmanager.audit.AuditService;
import com.bcmanager.auth.AdminPrincipal;
import com.bcmanager.auth.CurrentAdmin;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.group.BcGroup;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.member.Member;
import com.bcmanager.member.MemberRepository;
import com.bcmanager.messaging.dto.CampaignRequest;
import com.bcmanager.messaging.dto.CampaignResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Greetings (festivals, birthdays, anniversaries) and custom broadcasts, scheduled for a later time. */
@Service
public class CampaignService {

    /** Topics of a custom broadcast, shown in the screen. */
    public static final Map<String, String> BROADCAST_TOPICS = topics();

    private static final Logger log = LoggerFactory.getLogger(CampaignService.class);

    private final CampaignRepository campaigns;
    private final GroupRepository groups;
    private final MemberRepository members;
    private final MessageEnqueueService enqueue;
    private final MessagingSettings settings;
    private final AuditService audit;
    private final TransactionTemplate tx;
    private final Clock clock;

    public CampaignService(CampaignRepository campaigns, GroupRepository groups, MemberRepository members,
                           MessageEnqueueService enqueue, MessagingSettings settings, AuditService audit,
                           PlatformTransactionManager txManager, Clock clock) {
        this.campaigns = campaigns;
        this.groups = groups;
        this.members = members;
        this.enqueue = enqueue;
        this.settings = settings;
        this.audit = audit;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    private static Map<String, String> topics() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("OFFICE_CLOSED", "Office closed");
        m.put("HOLIDAY_NOTICE", "Holiday notice");
        m.put("MEETING_REMINDER", "Meeting reminder");
        m.put("SYSTEM_UPDATE", "System update");
        m.put("CUSTOM", "Custom message");
        return m;
    }

    @Transactional
    public CampaignResponse create(CampaignRequest r) {
        if (!r.whatsapp() && !r.email()) {
            throw new BadRequestException("Choose WhatsApp, e-mail or both.");
        }
        String occasion = r.occasion().trim().toUpperCase(java.util.Locale.ENGLISH);
        String body = r.body() == null || r.body().isBlank() ? null : r.body().replace("\r\n", "\n").strip();
        if (r.kind() == Campaign.Kind.GREETING) {
            if (!TemplateCodes.OCCASIONS.containsKey(occasion)) {
                throw new BadRequestException("Unknown greeting '" + occasion + "'.");
            }
        } else {
            if (!BROADCAST_TOPICS.containsKey(occasion)) {
                throw new BadRequestException("Unknown message topic '" + occasion + "'.");
            }
            if (body == null) {
                throw new BadRequestException("A broadcast needs a message.");
            }
        }
        String subject = r.subject() == null || r.subject().isBlank() ? null : r.subject().trim();
        if (body != null) {
            Set<String> unknown = new HashSet<>(PlaceholderRenderer.unknown(body));
            unknown.addAll(PlaceholderRenderer.unknown(subject == null ? "" : subject));
            if (!unknown.isEmpty()) {
                throw new BadRequestException("Unknown placeholder in the message: " + String.join(", ", unknown) + ".");
            }
            if (subject == null) {
                subject = r.title().trim();
            }
        }
        Campaign c = new Campaign();
        c.setKind(r.kind());
        c.setOccasion(occasion);
        c.setTitle(r.title().trim());
        c.setSubject(subject);
        c.setBody(body);
        c.setAudience(r.audience());
        c.setWhatsapp(r.whatsapp());
        c.setEmail(r.email());
        switch (r.audience()) {
            case GROUP -> {
                if (r.groupId() == null || !groups.existsById(r.groupId())) {
                    throw new BadRequestException("Choose a BC.");
                }
                c.setGroupId(r.groupId());
            }
            case MEMBERS -> {
                if (r.memberIds() == null || r.memberIds().isEmpty()) {
                    throw new BadRequestException("Choose at least one member.");
                }
                c.setMemberIds(new HashSet<>(r.memberIds()));
            }
            case ALL -> { }
        }
        Instant now = Instant.now(clock);
        c.setScheduledAt(r.scheduledAt() == null ? now : r.scheduledAt().atZone(settings.zone()).toInstant());
        c.setState(Campaign.State.SCHEDULED);
        c.setCreatedBy(CurrentAdmin.find().map(AdminPrincipal::username).orElse("system"));
        Campaign saved = campaigns.save(c);
        audit.log("CAMPAIGN_SCHEDULED", "Campaign", saved.getId(), saved.getTitle() + " at " + saved.getScheduledAt());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CampaignResponse> list() {
        return campaigns.findAllByOrderByScheduledAtDesc(PageRequest.of(0, 200)).stream().map(this::toResponse).toList();
    }

    @Transactional
    public CampaignResponse cancel(Long id) {
        Campaign c = campaigns.findById(id).orElseThrow(() -> new ResourceNotFoundException("Campaign", id));
        if (c.getState() != Campaign.State.SCHEDULED) {
            throw new BusinessRuleException("Only a scheduled message can be cancelled.");
        }
        c.setState(Campaign.State.CANCELLED);
        audit.log("CAMPAIGN_CANCELLED", "Campaign", id, c.getTitle());
        return toResponse(campaigns.save(c));
    }

    /** Sends every campaign whose time has come. Called every minute by the scheduler. */
    public void processDue() {
        List<Campaign> due = campaigns.findByStateAndScheduledAtLessThanEqualOrderByScheduledAtAsc(Campaign.State.SCHEDULED, Instant.now(clock));
        for (Campaign c : due) {
            Long id = c.getId();
            Boolean claimed = tx.execute(s -> {
                Campaign fresh = campaigns.findById(id).orElse(null);
                if (fresh == null || fresh.getState() != Campaign.State.SCHEDULED) {
                    return false;
                }
                fresh.setState(Campaign.State.PROCESSING);
                campaigns.save(fresh);
                return true;
            });
            if (!Boolean.TRUE.equals(claimed)) {
                continue;
            }
            try {
                tx.executeWithoutResult(s -> run(id));
            } catch (RuntimeException ex) {
                log.error("Campaign {} failed.", id, ex);
                tx.executeWithoutResult(s -> campaigns.findById(id).ifPresent(f -> {
                    f.setState(Campaign.State.FAILED);
                    f.setProcessedAt(Instant.now(clock));
                    f.setErrorMessage(String.valueOf(ex.getMessage()).substring(0, Math.min(255, String.valueOf(ex.getMessage()).length())));
                    campaigns.save(f);
                }));
            }
        }
    }

    private void run(Long id) {
        Campaign c = campaigns.findById(id).orElseThrow();
        List<Member> audience = switch (c.getAudience()) {
            case ALL -> members.findAllActiveInActiveGroups();
            case GROUP -> members.findActiveInGroups(List.of(c.getGroupId()));
            case MEMBERS -> members.findActiveByIds(c.getMemberIds());
        };
        MessageType type = c.getKind() == Campaign.Kind.GREETING ? MessageType.GREETING : MessageType.BROADCAST;
        String code = TemplateCodes.GREETING_PREFIX + c.getOccasion();
        String org = settings.organization();
        Set<String> seen = new HashSet<>();
        List<Target> targets = new ArrayList<>();
        for (Member m : audience) {
            // A person who sits in several BCs gets the message once.
            String identity = m.getPhone() != null ? "p" + m.getPhone() : m.getEmail() != null ? "e" + m.getEmail().toLowerCase(java.util.Locale.ENGLISH) : "m" + m.getId();
            if (!seen.add(identity)) {
                continue;
            }
            Target t = Targets.member(m, null, Targets.base(org, m, null), "CAMPAIGN:" + c.getId() + ":m" + m.getId())
                    .withText(c.getSubject(), c.getBody());
            targets.add(new Target(t.memberId(), t.name(), t.phone(), t.email(), t.language(), c.getAudience() == Campaign.Audience.GROUP ? t.groupId() : null,
                    c.getAudience() == Campaign.Audience.GROUP ? t.groupName() : null, null, c.getId(), t.values(), t.dedupeBase(),
                    t.customSubject(), t.customBody()));
        }
        Set<Channel> channels = EnumSet.noneOf(Channel.class);
        if (c.isWhatsapp()) {
            channels.add(Channel.WHATSAPP);
        }
        if (c.isEmail()) {
            channels.add(Channel.EMAIL);
        }
        EnqueueResult result = enqueue.enqueue(type, code, targets, channels);
        c.setState(Campaign.State.DONE);
        c.setRecipients(result.queued());
        c.setProcessedAt(Instant.now(clock));
        c.setErrorMessage(result.queued() == 0 ? "Nothing was queued: " + result : null);
        campaigns.save(c);
        log.info("Campaign {} '{}' processed: {}", c.getId(), c.getTitle(), result);
    }

    private CampaignResponse toResponse(Campaign c) {
        String groupName = c.getGroupId() == null ? null : groups.findById(c.getGroupId()).map(BcGroup::getName).orElse(null);
        LocalDateTime at = LocalDateTime.ofInstant(c.getScheduledAt(), settings.zone());
        return new CampaignResponse(c.getId(), c.getKind(), c.getOccasion(), c.getTitle(), c.getSubject(), c.getBody(),
                c.getAudience(), c.getGroupId(), groupName, c.getMemberIds().size(), c.isWhatsapp(), c.isEmail(), at,
                c.getState(), c.getRecipients(), c.getCreatedBy(), c.getProcessedAt(), c.getErrorMessage());
    }
}
