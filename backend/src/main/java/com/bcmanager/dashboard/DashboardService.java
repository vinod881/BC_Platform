package com.bcmanager.dashboard;

import com.bcmanager.admin.Admin;
import com.bcmanager.admin.AdminRepository;
import com.bcmanager.audit.AuditService;
import com.bcmanager.collection.CollectionRepository;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.dashboard.dto.DashboardResponse;
import com.bcmanager.dashboard.dto.DashboardResponse.GroupPoint;
import com.bcmanager.dashboard.dto.DashboardResponse.MonthPoint;
import com.bcmanager.dashboard.dto.DashboardResponse.ReceiverCard;
import com.bcmanager.dashboard.dto.DashboardResponse.ReceiverPoint;
import com.bcmanager.dashboard.dto.DashboardResponse.UpcomingWinner;
import com.bcmanager.group.BcGroup;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.member.MemberRepository;
import com.bcmanager.member.MemberStatus;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.payment.PaymentStatus;
import com.bcmanager.winner.WinnerRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Everything on the dashboard is computed from the payment rows on every request, so any change to a payment
 * (paid, pending, who received it) is reflected the next time the dashboard loads.
 */
@Service
public class DashboardService {

    private static final int TREND_MONTHS = 6;

    private final GroupRepository groupRepository;
    private final MemberRepository memberRepository;
    private final PaymentRepository paymentRepository;
    private final CollectionRepository collectionRepository;
    private final WinnerRepository winnerRepository;
    private final AdminRepository adminRepository;
    private final AuditService auditService;
    private final Clock clock;

    public DashboardService(GroupRepository groupRepository, MemberRepository memberRepository,
                            PaymentRepository paymentRepository, CollectionRepository collectionRepository,
                            WinnerRepository winnerRepository, AdminRepository adminRepository,
                            AuditService auditService, Clock clock) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.paymentRepository = paymentRepository;
        this.collectionRepository = collectionRepository;
        this.winnerRepository = winnerRepository;
        this.adminRepository = adminRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DashboardResponse build() {
        LocalDate today = LocalDate.now(clock);
        YearMonth current = YearMonth.from(today);

        Map<YearMonth, BigDecimal[]> trend = new LinkedHashMap<>();
        for (int i = TREND_MONTHS - 1; i >= 0; i--) {
            trend.put(current.minusMonths(i), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (Object[] row : paymentRepository.monthlyTotals(current.minusMonths(TREND_MONTHS - 1L).atDay(1), current.atDay(1))) {
            YearMonth month = YearMonth.from((LocalDate) row[0]);
            BigDecimal[] slot = trend.get(month);
            if (slot == null) {
                continue;
            }
            if (row[1] == PaymentStatus.PAID) {
                slot[0] = slot[0].add(big(row[4]));
            } else {
                slot[1] = slot[1].add(big(row[3]));
            }
        }
        List<MonthPoint> monthlyTrend = new ArrayList<>();
        trend.forEach((month, v) -> monthlyTrend.add(new MonthPoint(month, v[0], v[1])));
        BigDecimal[] now = trend.get(current);

        Map<Long, GroupAccumulator> perGroup = new HashMap<>();
        for (Object[] row : paymentRepository.groupTotalsForMonth(current.atDay(1))) {
            Long id = ((Number) row[0]).longValue();
            GroupAccumulator acc = perGroup.computeIfAbsent(id, k -> new GroupAccumulator());
            long count = ((Number) row[3]).longValue();
            if (row[2] == PaymentStatus.PAID) {
                acc.collected = acc.collected.add(big(row[5]));
                acc.paidCount += count;
            } else {
                acc.pending = acc.pending.add(big(row[4]));
                acc.pendingCount += count;
            }
        }
        // Every active BC gets a card, even one that has no payments yet this month.
        List<GroupPoint> breakdown = new ArrayList<>();
        for (BcGroup g : groupRepository.findByStatusOrderByNameAsc(GroupStatus.ACTIVE)) {
            GroupAccumulator acc = perGroup.getOrDefault(g.getId(), new GroupAccumulator());
            breakdown.add(new GroupPoint(g.getId(), g.getName(), g.getMonthlyAmount(), g.getSeats(), g.getDurationMonths(),
                    monthNumber(g, current), acc.collected, acc.pending, acc.paidCount, acc.pendingCount));
        }

        List<Object[]> receivedRows = paymentRepository.receivedByAdmin(current.atDay(1));
        List<Admin> admins = adminRepository.findAll();
        Map<Long, String> adminNames = admins.stream().collect(Collectors.toMap(Admin::getId, Admin::getFullName));
        BigDecimal assigned = BigDecimal.ZERO;
        long assignedCount = 0;
        List<ReceiverPoint> receivedBy = new ArrayList<>();
        Map<Long, Object[]> monthByAdmin = new HashMap<>();
        for (Object[] row : receivedRows) {
            Long adminId = ((Number) row[0]).longValue();
            BigDecimal amount = big(row[1]);
            long count = ((Number) row[2]).longValue();
            assigned = assigned.add(amount);
            assignedCount += count;
            monthByAdmin.put(adminId, new Object[]{amount, count});
            receivedBy.add(new ReceiverPoint(adminId, adminNames.getOrDefault(adminId, "Admin " + adminId), amount, count));
        }
        long paidCountAll = perGroup.values().stream().mapToLong(a -> a.paidCount).sum();
        BigDecimal collectedAll = now[0];
        if (paidCountAll > assignedCount) {
            receivedBy.add(new ReceiverPoint(null, "Not assigned", collectedAll.subtract(assigned), paidCountAll - assignedCount));
        }

        Map<Long, Object[]> totalByAdmin = new HashMap<>();
        for (Object[] row : paymentRepository.receivedByAdminAllTime()) {
            totalByAdmin.put(((Number) row[0]).longValue(), new Object[]{big(row[1]), ((Number) row[2]).longValue()});
        }
        ReceiverCard ajay = receiverCard("Ajay", admins, monthByAdmin, totalByAdmin);
        ReceiverCard akash = receiverCard("Akash", admins, monthByAdmin, totalByAdmin);

        BigDecimal fineCollected = BigDecimal.ZERO;
        BigDecimal finePending = BigDecimal.ZERO;
        for (Object[] row : paymentRepository.fineTotalsForMonth(current.atDay(1))) {
            if (row[0] == PaymentStatus.PAID) {
                fineCollected = fineCollected.add(big(row[1]));
            } else {
                finePending = finePending.add(big(row[1]));
            }
        }
        long pendingMembers = perGroup.values().stream().mapToLong(a -> a.pendingCount).sum();

        List<Object[]> todayRows = paymentRepository.paidOnDate(today);
        long todayCount = 0;
        BigDecimal todayAmount = BigDecimal.ZERO;
        if (!todayRows.isEmpty() && todayRows.get(0)[0] != null) {
            todayCount = ((Number) todayRows.get(0)[0]).longValue();
            todayAmount = big(todayRows.get(0)[1]);
        }

        return new DashboardResponse(current, groupRepository.countByStatus(GroupStatus.ACTIVE),
                memberRepository.countByStatusAndBcGroupStatus(MemberStatus.ACTIVE, GroupStatus.ACTIVE),
                now[0], now[1], now[0].add(now[1]), fineCollected, finePending, pendingMembers, ajay, akash, todayCount, todayAmount, upcoming(today), monthlyTrend,
                breakdown, receivedBy, auditService.recent(10));
    }

    private static ReceiverCard receiverCard(String name, List<Admin> admins, Map<Long, Object[]> month, Map<Long, Object[]> total) {
        Optional<Admin> found = admins.stream().filter(a -> matchesReceiver(a.getUsername(), a.getFullName(), name)).findFirst();
        if (found.isEmpty()) {
            return new ReceiverCard(false, null, name, BigDecimal.ZERO, 0, BigDecimal.ZERO);
        }
        Admin admin = found.get();
        Object[] m = month.getOrDefault(admin.getId(), new Object[]{BigDecimal.ZERO, 0L});
        Object[] t = total.getOrDefault(admin.getId(), new Object[]{BigDecimal.ZERO, 0L});
        return new ReceiverCard(true, admin.getId(), admin.getFullName(), (BigDecimal) m[0], (Long) m[1], (BigDecimal) t[0]);
    }

    /** An admin is "Ajay" when the username or the full name starts with that name, ignoring case. */
    static boolean matchesReceiver(String username, String fullName, String name) {
        String key = name.toLowerCase(Locale.ENGLISH);
        return startsWith(username, key) || startsWith(fullName, key);
    }

    private static boolean startsWith(String value, String key) {
        return value != null && value.trim().toLowerCase(Locale.ENGLISH).startsWith(key);
    }

    /** 1-based number of the month of the BC that the calendar month falls in, or 0 before the BC starts. */
    static int monthNumber(BcGroup g, YearMonth current) {
        long n = ChronoUnit.MONTHS.between(YearMonth.from(g.getStartMonth()), current) + 1;
        return (int) Math.max(0, Math.min(n, g.getDurationMonths()));
    }

    private List<UpcomingWinner> upcoming(LocalDate today) {
        Map<Long, MonthlyCollection> firstPerGroup = new LinkedHashMap<>();
        for (MonthlyCollection c : collectionRepository.findUpcomingForActiveGroups(today)) {
            firstPerGroup.putIfAbsent(c.getBcGroup().getId(), c);
        }
        Map<Long, Boolean> hasWinner = new HashMap<>();
        firstPerGroup.values().forEach(c -> hasWinner.put(c.getId(), winnerRepository.findByCollectionId(c.getId()).isPresent()));
        return firstPerGroup.values().stream()
                .limit(6)
                .map(c -> new UpcomingWinner(c.getBcGroup().getId(), c.getBcGroup().getName(), c.getId(), c.getBcDate(),
                        ChronoUnit.DAYS.between(today, c.getBcDate()), hasWinner.getOrDefault(c.getId(), false)))
                .toList();
    }

    private static BigDecimal big(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value instanceof BigDecimal b ? b : new BigDecimal(value.toString());
    }

    private static final class GroupAccumulator {
        private BigDecimal collected = BigDecimal.ZERO;
        private BigDecimal pending = BigDecimal.ZERO;
        private long paidCount;
        private long pendingCount;
    }
}
