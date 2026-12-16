package com.bcmanager.messaging;

import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.common.util.PhoneUtils;
import com.bcmanager.member.Member;
import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.payment.PaymentStatus;
import com.bcmanager.winner.Winner;
import com.bcmanager.winner.WinnerRepository;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes the text for the WhatsApp button of one member in one month, from the same editable templates (and the
 * member's own language) that the automatic messages use. Nothing is queued or sent: the admin sends it from their
 * own WhatsApp.
 */
@Service
public class WhatsAppComposeService {

    /** What the admin picked from the WhatsApp menu. */
    public enum Kind {
        /** "Your BC is tomorrow". */
        BC_REMINDER(TemplateCodes.BC_REMINDER),
        /** "Today is the BC date". */
        BC_DAY(TemplateCodes.BC_DAY),
        /** The winner of this month, taken from the winner the admin saved. */
        WINNER(TemplateCodes.WINNER),
        /** "Pay your pending amount" with the BC name and the pending month. */
        PENDING_PAYMENT(TemplateCodes.PENDING_PAYMENT);

        private final String templateCode;

        Kind(String templateCode) {
            this.templateCode = templateCode;
        }
    }

    public record Composed(String phone, String text) {
    }

    private final PaymentRepository payments;
    private final WinnerRepository winners;
    private final TemplateService templates;
    private final MessagingSettings settings;

    public WhatsAppComposeService(PaymentRepository payments, WinnerRepository winners, TemplateService templates,
                                  MessagingSettings settings) {
        this.payments = payments;
        this.winners = winners;
        this.templates = templates;
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public Composed compose(Long paymentId, Kind kind) {
        Payment p = payments.findById(paymentId).orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        Member member = p.getMember();
        if (!PhoneUtils.isValid(member.getPhone())) {
            throw new BusinessRuleException(member.getName() + " has no valid phone number.");
        }
        Map<String, String> values = Targets.payment(settings.organization(), p);
        if (kind == Kind.PENDING_PAYMENT && p.getStatus() == PaymentStatus.PAID) {
            throw new BusinessRuleException(member.getName() + " has already paid for this month.");
        }
        if (kind == Kind.WINNER) {
            Long groupId = p.getCollection().getBcGroup().getId();
            Winner winner = winners.findForMonth(p.getCollection().getMonthStart()).stream()
                    .filter(w -> w.getBcGroup().getId().equals(groupId))
                    .findFirst()
                    .orElseThrow(() -> new BusinessRuleException("Choose the winner for this month first, then send the winner message."));
            values.put("WinnerName", winner.getMember().getName());
            values.put("SeatNo", String.valueOf(winner.getMember().getSeatNo()));
        }
        String language = member.getLanguage() == null || member.getLanguage().isBlank() ? settings.defaultLanguage() : member.getLanguage();
        TemplateService.Resolved template = templates.resolve(kind.templateCode, language);
        String text = Greeting.apply(template.language(), template.body(), PlaceholderRenderer.render(template.body(), values), member.getName());
        return new Composed(member.getPhone(), text);
    }
}
