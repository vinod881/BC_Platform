package com.bcmanager.messaging;

import com.bcmanager.audit.AuditService;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.messaging.dto.ManualWhatsAppItem;
import com.bcmanager.messaging.provider.ManualWhatsAppSender;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The "WhatsApp to send" list: messages prepared by the system that an admin sends from their own WhatsApp. */
@Service
public class ManualWhatsAppService {

    private final MessageLogRepository repository;
    private final AuditService audit;
    private final Clock clock;

    public ManualWhatsAppService(MessageLogRepository repository, AuditService audit, Clock clock) {
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ManualWhatsAppItem> waiting() {
        return repository.findByChannelAndProviderAndStatusOrderByGroupNameAscMemberNameAscIdAsc(
                        Channel.WHATSAPP, ManualWhatsAppSender.PROVIDER_ID, MessageStatus.QUEUED).stream()
                .map(m -> new ManualWhatsAppItem(m.getId(), m.getMessageType(), m.getMemberName(), m.getPhone(),
                        m.getGroupName(), m.getMessage(), m.getCreatedAt()))
                .toList();
    }

    /** The admin pressed Send in WhatsApp. */
    @Transactional
    public void markSent(Long id) {
        MessageLog m = waitingRow(id);
        m.setStatus(MessageStatus.SENT);
        m.setSentAt(Instant.now(clock));
        m.setErrorMessage(null);
        audit.log("WHATSAPP_SENT_MANUALLY", "MessageLog", id, m.getMemberName() + " " + m.getMessageType());
    }

    /** The admin decided not to send this one. */
    @Transactional
    public void skip(Long id) {
        MessageLog m = waitingRow(id);
        m.setStatus(MessageStatus.FAILED);
        m.setErrorMessage("Skipped by an admin.");
        audit.log("WHATSAPP_SKIPPED", "MessageLog", id, m.getMemberName() + " " + m.getMessageType());
    }

    private MessageLog waitingRow(Long id) {
        MessageLog m = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Message", id));
        if (m.getChannel() != Channel.WHATSAPP || !ManualWhatsAppSender.PROVIDER_ID.equals(m.getProvider())
                || m.getStatus() != MessageStatus.QUEUED) {
            throw new BusinessRuleException("This message is not waiting in the WhatsApp to send list.");
        }
        return m;
    }
}
