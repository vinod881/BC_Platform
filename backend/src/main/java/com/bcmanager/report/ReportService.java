package com.bcmanager.report;

import com.bcmanager.audit.AuditService;
import com.bcmanager.collection.CollectionRepository;
import com.bcmanager.collection.CollectionStatus;
import com.bcmanager.collection.CollectionService;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.collection.dto.CollectionResponse;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.group.BcGroup;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.member.Member;
import com.bcmanager.member.MemberRepository;
import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.payment.PaymentStatus;
import com.bcmanager.payment.PaymentService;
import com.bcmanager.payment.dto.PaymentResponse;
import com.bcmanager.settings.SettingService;
import com.bcmanager.winner.Winner;
import com.bcmanager.winner.WinnerRepository;
import com.bcmanager.winner.WinnerService;
import com.bcmanager.winner.dto.WinnerResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import com.bcmanager.common.web.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds every report as tables, then renders them to Excel or PDF. */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private static final DateTimeFormatter MONTH_NAME = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final GroupRepository groupRepository;
    private final MemberRepository memberRepository;
    private final CollectionRepository collectionRepository;
    private final CollectionService collectionService;
    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;
    private final WinnerService winnerService;
    private final WinnerRepository winnerRepository;
    private final SettingService settingService;
    private final AuditService auditService;
    private final Clock clock;

    public ReportService(GroupRepository groupRepository, MemberRepository memberRepository,
                         CollectionRepository collectionRepository, CollectionService collectionService,
                         PaymentRepository paymentRepository, PaymentService paymentService,
                         WinnerService winnerService, WinnerRepository winnerRepository,
                         SettingService settingService, AuditService auditService, Clock clock) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.collectionRepository = collectionRepository;
        this.collectionService = collectionService;
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
        this.winnerService = winnerService;
        this.winnerRepository = winnerRepository;
        this.settingService = settingService;
        this.auditService = auditService;
        this.clock = clock;
    }

    public ReportFile monthly(Long groupId, YearMonth month, ReportFormat format) {
        BcGroup group = group(groupId);
        MonthlyCollection c = collectionRepository.findByBcGroupIdAndMonthStart(groupId, month.atDay(1))
                .orElseThrow(() -> new ResourceNotFoundException("Month " + month + " of BC", groupId));
        TabularReport report = monthTable(group, c);
        return render(group.getName() + " " + month + " monthly report", format, List.of(report));
    }

    /** The Excel file of one month: the member table and a summary sheet. Used for the automatic monthly export. */
    public ReportFile monthWorkbook(Long collectionId) {
        MonthlyCollection c = collectionRepository.findDetailedById(collectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Month", collectionId));
        BcGroup group = c.getBcGroup();
        YearMonth month = YearMonth.from(c.getMonthStart());
        return render(group.getName() + " " + month, ReportFormat.XLSX, List.of(monthTable(group, c), summaryTable(group, c)));
    }

    private TabularReport summaryTable(BcGroup group, MonthlyCollection c) {
        List<Payment> payments = paymentRepository.findForCollection(c.getId());
        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        int paid = 0;
        int unpaid = 0;
        Map<String, BigDecimal> byReceiver = new TreeMap<>();
        for (Payment p : payments) {
            if (p.getStatus() == PaymentStatus.PAID) {
                collected = collected.add(p.getAmountPaid());
                paid++;
                String receiver = p.getPaidTo() == null ? "Not recorded" : p.getPaidTo().getFullName();
                byReceiver.merge(receiver, p.getAmountPaid(), BigDecimal::add);
            } else {
                pending = pending.add(p.getAmountDue());
                unpaid++;
            }
        }
        Optional<Winner> winner = winnerRepository.findByCollectionId(c.getId());
        YearMonth month = YearMonth.from(c.getMonthStart());
        List<List<Object>> rows = new ArrayList<>();
        rows.add(Arrays.asList("BC", group.getName()));
        rows.add(Arrays.asList("Month", month.format(MONTH_NAME)));
        rows.add(Arrays.asList("BC date", c.getBcDate()));
        rows.add(Arrays.asList("Last day to pay", c.getDueDate()));
        rows.add(Arrays.asList("State", c.getStatus() == CollectionStatus.LOCKED ? "Completed (read only)" : "Open"));
        rows.add(Arrays.asList("Winner", winner.map(w -> "Seat " + w.getMember().getSeatNo() + " - " + w.getMember().getName()).orElse("Not chosen")));
        rows.add(Arrays.asList("Winner payout", winner.map(Winner::getPayoutAmount).orElse(null)));
        rows.add(Arrays.asList("Members", payments.size()));
        rows.add(Arrays.asList("Paid", paid));
        rows.add(Arrays.asList("Pending", unpaid));
        rows.add(Arrays.asList("Collected", collected));
        rows.add(Arrays.asList("Pending amount", pending));
        byReceiver.forEach((name, amount) -> rows.add(Arrays.asList("Received by " + name, amount)));
        return new TabularReport("Summary", group.getName() + " - " + month.format(MONTH_NAME) + " summary", null,
                List.of("Item", "Value"), rows, null);
    }

    public ReportFile yearly(Long groupId, int year, ReportFormat format) {
        BcGroup group = group(groupId);
        List<List<Object>> rows = new ArrayList<>();
        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        long paid = 0;
        long unpaid = 0;
        for (CollectionResponse c : collectionService.listForGroup(groupId)) {
            if (c.month().getYear() != year) {
                continue;
            }
            rows.add(Arrays.asList(c.month().format(MONTH_NAME), c.bcDate(), c.dueDate(), c.paidCount(), c.pendingCount(),
                    c.collectedAmount(), c.pendingAmount(),
                    c.winnerName() == null ? "" : c.winnerSeatNo() + " - " + c.winnerName()));
            collected = collected.add(c.collectedAmount());
            pending = pending.add(c.pendingAmount());
            paid += c.paidCount();
            unpaid += c.pendingCount();
        }
        TabularReport report = new TabularReport("Year " + year, group.getName() + " - yearly report " + year,
                "Month by month collection for " + year,
                List.of("Month", "BC date", "Last day to pay", "Paid", "Pending", "Collected", "Pending amount", "Winner"),
                rows, Arrays.asList("Total", null, null, paid, unpaid, collected, pending, null));
        return render(group.getName() + " yearly report " + year, format, List.of(report));
    }

    public ReportFile register(Long groupId, ReportFormat format) {
        BcGroup group = group(groupId);
        List<TabularReport> sheets = new ArrayList<>();
        List<List<Object>> summaryRows = new ArrayList<>();
        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        List<CollectionResponse> months = collectionService.listForGroup(groupId);
        for (CollectionResponse c : months) {
            summaryRows.add(Arrays.asList(c.month().format(MONTH_NAME), c.bcDate(), c.dueDate(), c.paidCount(),
                    c.pendingCount(), c.collectedAmount(), c.pendingAmount(),
                    c.winnerName() == null ? "" : c.winnerSeatNo() + " - " + c.winnerName()));
            collected = collected.add(c.collectedAmount());
            pending = pending.add(c.pendingAmount());
        }
        sheets.add(new TabularReport("Summary", group.getName() + " - register summary",
                group.getSeats() + " seats, " + group.getMonthlyAmount().stripTrailingZeros().toPlainString()
                        + " per month, " + group.getDurationMonths() + " months",
                List.of("Month", "BC date", "Last day to pay", "Paid", "Pending", "Collected", "Pending amount", "Winner"),
                summaryRows, Arrays.asList("Total", null, null, null, null, collected, pending, null)));
        sheets.add(membersTable(group));
        for (MonthlyCollection c : collectionRepository.findByBcGroupIdOrderByMonthStartAsc(groupId)) {
            sheets.add(monthTable(group, c));
        }
        auditService.log("REPORT_EXPORTED", "BcGroup", groupId, "register " + format);
        return render(group.getName() + " register", format, sheets);
    }

    public ReportFile members(Long groupId, ReportFormat format) {
        BcGroup group = group(groupId);
        return render(group.getName() + " members", format, List.of(membersTable(group)));
    }

    public ReportFile memberStatement(Long memberId, ReportFormat format) {
        Member member = memberRepository.findDetailedById(memberId).orElseThrow(() -> new ResourceNotFoundException("Member", memberId));
        LocalDate today = LocalDate.now(clock);
        List<PaymentResponse> history = paymentService.history(memberId);
        List<List<Object>> rows = new ArrayList<>();
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        for (int i = history.size() - 1; i >= 0; i--) {
            PaymentResponse p = history.get(i);
            String state = p.status() == PaymentStatus.PAID ? (p.late() ? "Paid late" : "Paid") : (p.overdue() ? "Overdue" : "Pending");
            rows.add(Arrays.asList(p.month().format(MONTH_NAME), p.dueDate(), p.amountDue(), state, p.paidDate(),
                    p.paidToName(), p.receiptNo(), p.amountPaid()));
            paid = paid.add(p.amountPaid());
            if (p.status() == PaymentStatus.PENDING) {
                pending = pending.add(p.amountDue());
            }
        }
        TabularReport report = new TabularReport("Statement", "Member statement - " + member.getName(),
                member.getBcGroup().getName() + ", seat " + member.getSeatNo() + ", statement date " + today
                        + ", paid " + paid.stripTrailingZeros().toPlainString() + ", pending " + pending.stripTrailingZeros().toPlainString(),
                List.of("Month", "Due date", "Amount due", "Status", "Date paid", "Paid to", "Receipt", "Amount paid"),
                rows, Arrays.asList("Total", null, null, null, null, null, null, paid));
        return render(member.getName() + " statement", format, List.of(report));
    }

    public ReportFile winners(Long groupId, ReportFormat format) {
        BcGroup group = group(groupId);
        List<List<Object>> rows = new ArrayList<>();
        BigDecimal payouts = BigDecimal.ZERO;
        for (WinnerResponse w : winnerService.listForGroup(groupId)) {
            rows.add(Arrays.asList(w.month().format(MONTH_NAME), w.seatNo(), w.memberName(), w.memberPhone(), w.payoutAmount(),
                    w.totalPaidByMember(), w.selectedBy(), w.notes()));
            payouts = payouts.add(w.payoutAmount());
        }
        TabularReport report = new TabularReport("Winners", group.getName() + " - winners", "Winner of every month so far",
                List.of("Month", "Seat", "Winner", "Phone", "Payout", "Total paid by winner", "Selected by", "Notes"),
                rows, Arrays.asList("Total", null, null, null, payouts, null, null, null));
        return render(group.getName() + " winners", format, List.of(report));
    }

    public ReportFile pending(Long groupId, ReportFormat format) {
        LocalDate today = LocalDate.now(clock);
        PageResponse<PaymentResponse> page = paymentService.listPending(groupId, null, false, 0, 200);
        List<List<Object>> rows = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (PaymentResponse p : page.content()) {
            rows.add(Arrays.asList(p.groupName(), p.month().format(MONTH_NAME), p.seatNo(), p.memberName(), p.memberPhone(),
                    p.dueDate(), p.overdue() ? "Overdue" : "Pending", p.fineAmount(), p.amountDue()));
            total = total.add(p.amountDue());
        }
        TabularReport report = new TabularReport("Pending", "Pending payments", "As on " + today
                + (page.totalElements() > page.content().size() ? " (first " + page.content().size() + " of " + page.totalElements() + ")" : ""),
                List.of("BC", "Month", "Seat", "Member", "Phone", "Due date", "Status", "Fine", "Amount (with fine)"),
                rows, Arrays.asList("Total", null, null, null, null, null, null, null, total));
        return render("pending payments", format, List.of(report));
    }

    private TabularReport monthTable(BcGroup group, MonthlyCollection c) {
        LocalDate today = LocalDate.now(clock);
        List<List<Object>> rows = new ArrayList<>();
        BigDecimal due = BigDecimal.ZERO;
        BigDecimal fines = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        for (Payment p : paymentRepository.findForCollection(c.getId())) {
            boolean isPaid = p.getStatus() == PaymentStatus.PAID;
            boolean late = isPaid && p.getPaidDate() != null && p.getPaidDate().isAfter(c.getDueDate());
            String state = isPaid ? (late ? "Paid late" : "Paid") : (today.isAfter(c.getDueDate()) ? "Overdue" : "Pending");
            BigDecimal pendingAmount = isPaid ? BigDecimal.ZERO : p.getAmountDue();
            rows.add(Arrays.asList(p.getMember().getSeatNo(), p.getMember().getName(), p.getMember().getPhone(),
                    p.getAmountDue(), p.getFineAmount(), state, p.getPaidDate(), p.getPaidTo() == null ? null : p.getPaidTo().getFullName(),
                    p.getAmountPaid(), pendingAmount));
            due = due.add(p.getAmountDue());
            fines = fines.add(p.getFineAmount());
            paid = paid.add(p.getAmountPaid());
            pending = pending.add(pendingAmount);
        }
        YearMonth month = YearMonth.from(c.getMonthStart());
        return new TabularReport(month.format(MONTH_NAME), group.getName() + " - " + month.format(MONTH_NAME),
                "BC day " + c.getBcDate() + ", last day to pay " + c.getDueDate() + ", " + c.getStatus().name().toLowerCase(),
                List.of("Seat", "Member", "Phone", "Amount due (with fine)", "Fine", "Status", "Date paid", "Paid to", "Paid amount", "Pending amount"),
                rows, Arrays.asList(null, "Total", null, due, fines, null, null, null, paid, pending));
    }

    private TabularReport membersTable(BcGroup group) {
        List<List<Object>> rows = new ArrayList<>();
        for (Member m : memberRepository.findByBcGroupIdOrderBySeatNoAsc(group.getId())) {
            rows.add(Arrays.asList(m.getSeatNo(), m.getName(), m.getPhone(), m.getMonthlyAmount(), m.getJoiningDate(),
                    m.getStatus().name().toLowerCase(), m.getDetails()));
        }
        return new TabularReport("Members", group.getName() + " - members", rows.size() + " members",
                List.of("Seat", "Name", "Phone", "Monthly amount", "Joined", "Status", "Details"), rows, null);
    }

    private BcGroup group(Long id) {
        return groupRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("BC group", id));
    }

    private ReportFile render(String baseName, ReportFormat format, List<TabularReport> tables) {
        byte[] content = format == ReportFormat.XLSX
                ? ExcelRenderer.render(tables)
                : PdfRenderer.render(settingService.getString(SettingService.ORGANIZATION_NAME), tables);
        String safe = baseName.replaceAll("[^A-Za-z0-9._ -]", "_").trim().replaceAll("\\s+", " ");
        return new ReportFile(safe + "." + format.extension(), format.contentType(), content);
    }
}
