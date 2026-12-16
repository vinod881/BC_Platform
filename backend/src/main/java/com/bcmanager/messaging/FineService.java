package com.bcmanager.messaging;

import com.bcmanager.audit.AuditService;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.collection.CollectionStatus;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentMapper;
import com.bcmanager.payment.dto.PaymentResponse;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.payment.PaymentStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adds the late fine. A fine is added once per payment, to payments still unpaid after the due date. It is added to
 * the amount due, so every total, report and Excel file shows the new amount without any extra calculation.
 */
@Service
public class FineService {

    private static final Logger log = LoggerFactory.getLogger(FineService.class);

    private final PaymentRepository payments;
    private final MessagingSettings settings;
    private final AuditService audit;
    private final PaymentMapper mapper;
    private final Clock clock;

    public FineService(PaymentRepository payments, MessagingSettings settings, AuditService audit, PaymentMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.payments = payments;
        this.settings = settings;
        this.audit = audit;
        this.clock = clock;
    }

    /** Applies fines for every payment that is unpaid after its due date. Safe to run many times. */
    @Transactional
    public int applyDueFines(LocalDate today) {
        BigDecimal fine = settings.fineAmount();
        if (!settings.fineEnabled() || fine.signum() <= 0) {
            return 0;
        }
        Instant now = Instant.now(clock);
        List<Payment> due = payments.findFineCandidates(today);
        int applied = 0;
        for (Payment p : due) {
            if (p.applyFine(fine, now)) {
                applied++;
            }
        }
        payments.saveAll(due);
        if (applied > 0) {
            audit.log("FINES_APPLIED", "Payment", null, applied + " payments fined Rs " + Fmt.money(fine) + " on " + today);
            log.info("Fines applied: {} payments, Rs {} each", applied, Fmt.money(fine));
        }
        return applied;
    }

    /** Removes the fine from one unpaid payment (an admin decision, for example a late payment that was agreed). */
    @Transactional
    public PaymentResponse waive(Long paymentId) {
        Payment p = payments.findDetailedById(paymentId).orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        if (p.getCollection().getBcGroup().getStatus() != GroupStatus.ACTIVE || p.getCollection().getStatus() == CollectionStatus.LOCKED) {
            throw new BusinessRuleException("This month is locked or the BC is not active, so the fine cannot be changed.");
        }
        if (p.getStatus() != PaymentStatus.PENDING) {
            throw new BusinessRuleException("The fine of a paid payment cannot be removed.");
        }
        if (!p.waiveFine()) {
            throw new BusinessRuleException("This payment has no fine.");
        }
        audit.log("FINE_WAIVED", "Payment", paymentId, p.getMember().getName() + " " + p.getCollection().getMonthStart());
        return mapper.toResponse(payments.save(p), LocalDate.now(clock));
    }
}
