package com.bcmanager.receipts;

import com.bcmanager.admin.Admin;
import com.bcmanager.admin.AdminRepository;
import com.bcmanager.collection.CollectionRepository;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.group.BcGroup;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.receipts.ReceiptDtos.BcReceipt;
import com.bcmanager.receipts.ReceiptDtos.DashboardReceipts;
import com.bcmanager.receipts.ReceiptDtos.GroupReceipts;
import com.bcmanager.receipts.ReceiptDtos.MonthReceipts;
import com.bcmanager.receipts.ReceiptDtos.ReceiverAmount;
import com.bcmanager.receipts.ReceiptDtos.ReceiverBlock;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers "how many members paid Ajay, how many paid Akash, and how much" for one BC (every month) and for the
 * dashboard (every active BC). Ajay and Akash are always listed, even with zero; any other admin who really
 * received money is listed too, so no payment is ever hidden.
 */
@Service
@Transactional(readOnly = true)
public class ReceiptsService {

    private static final Pattern COLLECTORS = Pattern.compile("^(ajay|akash).*", Pattern.CASE_INSENSITIVE);

    private final PaymentRepository paymentRepository;
    private final AdminRepository adminRepository;
    private final CollectionRepository collectionRepository;
    private final GroupRepository groupRepository;
    private final Clock clock;

    public ReceiptsService(PaymentRepository paymentRepository, AdminRepository adminRepository,
                           CollectionRepository collectionRepository, GroupRepository groupRepository, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.adminRepository = adminRepository;
        this.collectionRepository = collectionRepository;
        this.groupRepository = groupRepository;
        this.clock = clock;
    }

    /** The receivers that are always shown: admins named Ajay or Akash, or every enabled admin when there are none. */
    private Map<Long, String> baseReceivers() {
        List<Admin> enabled = adminRepository.findByEnabledTrueOrderByFullNameAsc();
        List<Admin> named = enabled.stream()
                .filter(a -> isCollector(a.getFullName()) || isCollector(a.getUsername()))
                .toList();
        Map<Long, String> out = new LinkedHashMap<>();
        for (Admin a : named.isEmpty() ? enabled : named) {
            out.put(a.getId(), a.getFullName());
        }
        return out;
    }

    static boolean isCollector(String name) {
        return name != null && COLLECTORS.matcher(name.trim()).matches();
    }

    public GroupReceipts forGroup(Long groupId) {
        BcGroup group = groupRepository.findById(groupId).orElseThrow(() -> new ResourceNotFoundException("BC group", groupId));
        Map<Long, String> names = baseReceivers();
        // month -> admin -> [count, amount]
        Map<LocalDate, Map<Long, BigDecimal[]>> byMonth = new LinkedHashMap<>();
        Map<Long, BigDecimal[]> totals = new LinkedHashMap<>();
        for (Object[] r : paymentRepository.receiptsForGroup(groupId)) {
            Long adminId = (Long) r[2];
            names.putIfAbsent(adminId, (String) r[3]);
            LocalDate month = (LocalDate) r[4];
            add(byMonth.computeIfAbsent(month, k -> new LinkedHashMap<>()), adminId, (Long) r[5], (BigDecimal) r[6]);
            add(totals, adminId, (Long) r[5], (BigDecimal) r[6]);
        }
        Map<LocalDate, Object[]> unassigned = new LinkedHashMap<>();
        for (Object[] r : paymentRepository.unassignedForGroup(groupId)) {
            unassigned.put((LocalDate) r[0], r);
        }
        List<MonthReceipts> months = new ArrayList<>();
        for (MonthlyCollection c : collectionRepository.findByBcGroupIdOrderByMonthStartAsc(groupId)) {
            Map<Long, BigDecimal[]> row = byMonth.getOrDefault(c.getMonthStart(), Map.of());
            Object[] un = unassigned.get(c.getMonthStart());
            months.add(new MonthReceipts(c.getId(), c.getMonthStart(), c.getStatus().name(), lines(names, row),
                    un == null ? 0 : (Long) un[1], un == null ? BigDecimal.ZERO : (BigDecimal) un[2]));
        }
        return new GroupReceipts(group.getId(), group.getName(), lines(names, totals), months);
    }

    public DashboardReceipts forDashboard() {
        LocalDate month = YearMonth.now(clock).atDay(1);
        Map<Long, String> names = baseReceivers();
        List<BcGroup> groups = groupRepository.findByStatusOrderByNameAsc(GroupStatus.ACTIVE);
        // admin -> group -> [monthCount, monthAmount, totalCount, totalAmount]
        Map<Long, Map<Long, BigDecimal[]>> data = new LinkedHashMap<>();
        for (Object[] r : paymentRepository.receiptsForActiveGroups()) {
            Long groupId = (Long) r[0];
            Long adminId = (Long) r[2];
            names.putIfAbsent(adminId, (String) r[3]);
            long count = (Long) r[5];
            BigDecimal amount = (BigDecimal) r[6];
            BigDecimal[] cell = data.computeIfAbsent(adminId, k -> new LinkedHashMap<>())
                    .computeIfAbsent(groupId, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            cell[2] = cell[2].add(BigDecimal.valueOf(count));
            cell[3] = cell[3].add(amount);
            if (month.equals(r[4])) {
                cell[0] = cell[0].add(BigDecimal.valueOf(count));
                cell[1] = cell[1].add(amount);
            }
        }
        List<ReceiverBlock> blocks = new ArrayList<>();
        for (Map.Entry<Long, String> e : names.entrySet()) {
            Map<Long, BigDecimal[]> perGroup = data.getOrDefault(e.getKey(), Map.of());
            List<BcReceipt> lines = new ArrayList<>();
            long monthCount = 0;
            long totalCount = 0;
            BigDecimal monthAmount = BigDecimal.ZERO;
            BigDecimal totalAmount = BigDecimal.ZERO;
            for (BcGroup g : groups) {
                BigDecimal[] c = perGroup.getOrDefault(g.getId(),
                        new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
                lines.add(new BcReceipt(g.getId(), g.getName(), c[0].longValue(), c[1], c[2].longValue(), c[3]));
                monthCount += c[0].longValue();
                monthAmount = monthAmount.add(c[1]);
                totalCount += c[2].longValue();
                totalAmount = totalAmount.add(c[3]);
            }
            blocks.add(new ReceiverBlock(e.getKey(), e.getValue(), monthCount, monthAmount, totalCount, totalAmount, lines));
        }
        long unCount = 0;
        BigDecimal unAmount = BigDecimal.ZERO;
        for (Object[] r : paymentRepository.unassignedForActiveGroups()) {
            unCount = r[0] == null ? 0 : (Long) r[0];
            unAmount = r[1] == null ? BigDecimal.ZERO : (BigDecimal) r[1];
        }
        return new DashboardReceipts(month, blocks, unCount, unAmount);
    }

    private static void add(Map<Long, BigDecimal[]> map, Long adminId, long count, BigDecimal amount) {
        BigDecimal[] cell = map.computeIfAbsent(adminId, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        cell[0] = cell[0].add(BigDecimal.valueOf(count));
        cell[1] = cell[1].add(amount);
    }

    private static List<ReceiverAmount> lines(Map<Long, String> names, Map<Long, BigDecimal[]> row) {
        List<ReceiverAmount> out = new ArrayList<>();
        for (Map.Entry<Long, String> e : names.entrySet()) {
            BigDecimal[] cell = row.getOrDefault(e.getKey(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            out.add(new ReceiverAmount(e.getKey(), e.getValue(), cell[0].longValue(), cell[1]));
        }
        return out;
    }
}
