package com.bcmanager.messaging;

import com.bcmanager.group.GroupRepository;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.payment.PaymentStatus;
import com.bcmanager.winner.Winner;
import com.bcmanager.winner.WinnerRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the end-of-month report and e-mails it to the report recipients (Ajay and Akash) from the settings. */
@Service
public class MonthlyReportService {

    private static final int MAX_LISTED = 100;

    private final PaymentRepository payments;
    private final WinnerRepository winners;
    private final GroupRepository groups;
    private final TemplateService templates;
    private final MessageEnqueueService enqueue;
    private final MessagingSettings settings;

    public MonthlyReportService(PaymentRepository payments, WinnerRepository winners, GroupRepository groups,
                                TemplateService templates, MessageEnqueueService enqueue, MessagingSettings settings) {
        this.payments = payments;
        this.winners = winners;
        this.groups = groups;
        this.templates = templates;
        this.enqueue = enqueue;
        this.settings = settings;
    }

    @Transactional
    public EnqueueResult sendFor(YearMonth month) {
        if (!settings.monthlyReportEnabled()) {
            return EnqueueResult.NONE;
        }
        List<String> emails = settings.reportEmails();
        if (emails.isEmpty()) {
            org.slf4j.LoggerFactory.getLogger(MonthlyReportService.class)
                    .info("Skipped: no report recipients are set (Settings > Monthly report e-mails).");
            return EnqueueResult.NONE;
        }
        String language = settings.defaultLanguage();
        TemplateService.Resolved template = templates.resolve(TemplateCodes.MONTHLY_REPORT, language);
        Map<String, String> values = Map.of("Month", Fmt.month(month), "Organization", settings.organization());
        String subject = PlaceholderRenderer.render(template.subject(), values);
        String body = PlaceholderRenderer.render(template.body(), values) + "\n\n" + sections(month);
        List<Target> targets = new ArrayList<>();
        for (String email : emails) {
            targets.add(new Target(null, "Report recipient", null, email, language, null, null, null, null, Map.of(),
                    "MONTHLY_REPORT:" + month + ":" + email.toLowerCase(java.util.Locale.ENGLISH), subject, body));
        }
        return enqueue.enqueue(MessageType.MONTHLY_REPORT, TemplateCodes.MONTHLY_REPORT, targets, EnumSet.of(Channel.EMAIL));
    }

    /** The report text. Public so the settings screen can offer a preview. */
    @Transactional(readOnly = true)
    public String sections(YearMonth month) {
        LocalDate first = month.atDay(1);
        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        for (Object[] row : payments.monthlyTotals(first, first)) {
            if (row[1] == PaymentStatus.PAID) {
                collected = collected.add(big(row[4]));
            } else {
                pending = pending.add(big(row[3]));
            }
        }
        BigDecimal fineCollected = BigDecimal.ZERO;
        BigDecimal finePending = BigDecimal.ZERO;
        for (Object[] row : payments.fineTotalsForMonth(first)) {
            if (row[0] == PaymentStatus.PAID) {
                fineCollected = fineCollected.add(big(row[1]));
            } else {
                finePending = finePending.add(big(row[1]));
            }
        }
        StringBuilder out = new StringBuilder("## Summary\n");
        out.append("- Total BC groups: ").append(groups.countByStatus(GroupStatus.ACTIVE)).append('\n');
        out.append("- Collected amount (including fines): Rs ").append(Fmt.money(collected)).append('\n');
        out.append("- Pending amount (including fines): Rs ").append(Fmt.money(pending)).append('\n');
        out.append("- Fine collected: Rs ").append(Fmt.money(fineCollected)).append('\n');
        out.append("- Fine pending: Rs ").append(Fmt.money(finePending)).append("\n\n");

        out.append("## Winners\n");
        List<Winner> won = winners.findForMonth(first);
        if (won.isEmpty()) {
            out.append("- No winner was chosen this month.\n");
        }
        for (Winner w : won) {
            out.append("- ").append(w.getBcGroup().getName()).append(": seat ").append(w.getMember().getSeatNo()).append(' ')
                    .append(w.getMember().getName()).append(" (payout Rs ").append(Fmt.money(w.getPayoutAmount())).append(")\n");
        }
        List<Payment> unpaid = payments.findPendingForMonth(first);
        out.append("\n## Pending members (").append(unpaid.size()).append(")\n");
        if (unpaid.isEmpty()) {
            out.append("- Everybody has paid.\n");
        }
        int shown = 0;
        for (Payment p : unpaid) {
            if (shown++ >= MAX_LISTED) {
                out.append("- ...and ").append(unpaid.size() - MAX_LISTED).append(" more. See the pending list in the app.\n");
                break;
            }
            out.append("- ").append(p.getCollection().getBcGroup().getName()).append(" - seat ").append(p.getMember().getSeatNo())
                    .append(' ').append(p.getMember().getName()).append(": Rs ").append(Fmt.money(p.getAmountDue()));
            if (p.getFineAmount().signum() > 0) {
                out.append(" (includes fine Rs ").append(Fmt.money(p.getFineAmount())).append(')');
            }
            out.append('\n');
        }
        return out.toString().stripTrailing();
    }

    private static BigDecimal big(Object v) {
        return v == null ? BigDecimal.ZERO : v instanceof BigDecimal b ? b : new BigDecimal(v.toString());
    }
}
