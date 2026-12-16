package com.bcmanager.messaging;

import com.bcmanager.common.util.PhoneUtils;
import com.bcmanager.messaging.provider.ManualWhatsAppSender;
import com.bcmanager.auth.AdminPrincipal;
import com.bcmanager.auth.CurrentAdmin;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Turns "send this to these people" into rows in the message outbox. It decides, per person and channel, whether a
 * message can be sent at all (channel switched on, provider configured, contact present) and never queues the same
 * message twice. Sending itself is done by {@link MessageDispatcher}.
 */
@Service
public class MessageEnqueueService {

    private static final Logger log = LoggerFactory.getLogger(MessageEnqueueService.class);
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int KEY_CHUNK = 500;

    private final MessageLogRepository repository;
    private final TemplateService templates;
    private final ChannelRouter router;
    private final MessagingSettings settings;
    private final ObjectProvider<MessageDispatcher> dispatcher;
    private final Clock clock;

    public MessageEnqueueService(MessageLogRepository repository, TemplateService templates, ChannelRouter router,
                                 MessagingSettings settings, ObjectProvider<MessageDispatcher> dispatcher, Clock clock) {
        this.repository = repository;
        this.templates = templates;
        this.router = router;
        this.settings = settings;
        this.dispatcher = dispatcher;
        this.clock = clock;
    }

    @Transactional
    public EnqueueResult enqueue(MessageType type, String templateCode, Collection<Target> targets, Set<Channel> requested) {
        if (targets.isEmpty()) {
            return EnqueueResult.NONE;
        }
        Set<Channel> usable = EnumSet.noneOf(Channel.class);
        for (Channel channel : requested) {
            if (!settings.enabled(channel)) {
                log.info("Skipped: {} is switched off in the settings ({} people not messaged on it).", channel, targets.size());
            } else if (router.find(channel).filter(ChannelSender::isConfigured).isEmpty()) {
                log.warn("Skipped: no configured provider for {}. {}", channel,
                        router.find(channel).map(ChannelSender::configurationHint).orElse("Choose a provider in the settings."));
            } else {
                usable.add(channel);
            }
        }
        int channelOff = (requested.size() - usable.size()) * targets.size();
        Instant now = Instant.now(clock);
        String actor = CurrentAdmin.find().map(AdminPrincipal::username).orElse("system");
        int maxRetries = settings.retryCount();
        Map<String, TemplateService.Resolved> cache = new HashMap<>();
        List<MessageLog> rows = new ArrayList<>();
        int noContact = 0;
        for (Target t : targets) {
            boolean any = false;
            for (Channel channel : usable) {
                String to = contact(channel, t);
                if (to == null) {
                    continue;
                }
                any = true;
                rows.add(row(type, templateCode, t, channel, to, now, actor, maxRetries, cache));
            }
            if (!any && !usable.isEmpty()) {
                noContact++;
                log.info("Skipped: {} has no usable contact for {} (type {}).", t.name(), usable, type);
            }
        }
        Set<String> existing = new HashSet<>();
        List<String> keys = rows.stream().map(MessageLog::getDedupeKey).toList();
        for (int i = 0; i < keys.size(); i += KEY_CHUNK) {
            existing.addAll(repository.findExistingKeys(keys.subList(i, Math.min(keys.size(), i + KEY_CHUNK))));
        }
        List<MessageLog> fresh = rows.stream().filter(r -> !existing.contains(r.getDedupeKey())).toList();
        repository.saveAll(fresh);
        EnqueueResult result = new EnqueueResult(fresh.size(), rows.size() - fresh.size(), noContact, channelOff);
        log.info("Notification {} enqueued: {}", type, result);
        if (!fresh.isEmpty()) {
            kickAfterCommit();
        }
        return result;
    }

    private MessageLog row(MessageType type, String templateCode, Target t, Channel channel, String to, Instant now,
                           String actor, int maxRetries, Map<String, TemplateService.Resolved> cache) {
        String language = t.language() == null || t.language().isBlank() ? settings.defaultLanguage() : t.language();
        String subject;
        String body;
        String usedLanguage;
        if (t.customBody() != null) {
            subject = PlaceholderRenderer.render(t.customSubject() == null ? "" : t.customSubject(), t.values());
            body = PlaceholderRenderer.render(t.customBody(), t.values());
            usedLanguage = language;
        } else {
            TemplateService.Resolved r = cache.computeIfAbsent(templateCode + "|" + language, k -> templates.resolve(templateCode, language));
            subject = PlaceholderRenderer.render(r.subject(), t.values());
            body = Greeting.apply(r.language(), r.body(), PlaceholderRenderer.render(r.body(), t.values()), t.name());
            usedLanguage = r.language();
        }
        MessageLog m = new MessageLog();
        m.setMessageType(type);
        m.setChannel(channel);
        m.setProvider(router.find(channel).map(ChannelSender::providerId).orElse(null));
        m.setMemberId(t.memberId());
        m.setMemberName(t.name());
        m.setPhone(channel == Channel.WHATSAPP ? to : t.phone());
        m.setEmail(channel == Channel.EMAIL ? to : t.email());
        m.setGroupId(t.groupId());
        m.setGroupName(t.groupName());
        m.setCollectionId(t.collectionId());
        m.setCampaignId(t.campaignId());
        m.setLanguage(usedLanguage);
        m.setSubject(subject.length() > 200 ? subject.substring(0, 200) : subject);
        m.setMessage(body);
        m.setStatus(MessageStatus.QUEUED);
        m.setMaxRetries(maxRetries);
        m.setNextAttemptAt(ManualWhatsAppSender.PROVIDER_ID.equals(m.getProvider()) ? ManualWhatsAppSender.PARKED : now);
        m.setCreatedBy(actor);
        m.setDedupeKey(t.dedupeBase() + ":" + channel.name());
        return m;
    }

    private static String contact(Channel channel, Target t) {
        return switch (channel) {
            case WHATSAPP -> PhoneUtils.isValid(t.phone()) ? t.phone() : null;
            case EMAIL -> t.email() != null && EMAIL.matcher(t.email().trim()).matches() ? t.email().trim() : null;
        };
    }

    private void kickAfterCommit() {
        MessageDispatcher d = dispatcher.getIfAvailable();
        if (d == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    d.kick();
                }
            });
        } else {
            d.kick();
        }
    }
}
