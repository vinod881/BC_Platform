package com.bcmanager.office;

import com.bcmanager.admin.Admin;
import com.bcmanager.admin.AdminRepository;
import com.bcmanager.audit.AuditService;
import com.bcmanager.auth.CurrentAdmin;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.office.OfficeDtos.AdminMoney;
import com.bcmanager.office.OfficeDtos.EntryRequest;
import com.bcmanager.office.OfficeDtos.EntryView;
import com.bcmanager.office.OfficeDtos.PayoutRequest;
import com.bcmanager.office.OfficeDtos.Summary;
import com.bcmanager.office.OfficeDtos.WinnerRow;
import com.bcmanager.winner.WinnerRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OfficeAccountService {

    private final OfficeQueryRepository query;
    private final WinnerPayoutRepository payouts;
    private final OfficeEntryRepository entries;
    private final WinnerRepository winnerRepository;
    private final AdminRepository adminRepository;
    private final AuditService audit;

    public OfficeAccountService(OfficeQueryRepository query, WinnerPayoutRepository payouts,
                                OfficeEntryRepository entries, WinnerRepository winnerRepository,
                                AdminRepository adminRepository, AuditService audit) {
        this.query = query;
        this.payouts = payouts;
        this.entries = entries;
        this.winnerRepository = winnerRepository;
        this.adminRepository = adminRepository;
        this.audit = audit;
    }

    private static BigDecimal bd(Object o) {
        return o == null ? BigDecimal.ZERO : (BigDecimal) o;
    }

    private static boolean inPeriod(LocalDate d, Integer year, Integer month) {
        if (d == null) {
            return year == null && month == null;
        }
        return (year == null || d.getYear() == year) && (month == null || d.getMonthValue() == month);
    }

    private Map<Long, String> adminNames() {
        Map<Long, String> names = new HashMap<>();
        for (Admin a : adminRepository.findAll()) {
            names.put(a.getId(), a.getFullName());
        }
        return names;
    }

    @Transactional(readOnly = true)
    public List<WinnerRow> winners(Long groupId, Integer year, Integer month) {
        Map<Long, BigDecimal[]> received = new HashMap<>();
        for (Object[] r : query.receivedPerCollection()) {
            received.put((Long) r[0], new BigDecimal[] {bd(r[5]), bd(r[6])});
        }
        Map<Long, WinnerPayout> payoutByWinner = new HashMap<>();
        for (WinnerPayout p : payouts.findAll()) {
            payoutByWinner.put(p.getWinnerId(), p);
        }
        Map<Long, String> names = adminNames();
        List<WinnerRow> rows = new ArrayList<>();
        for (Object[] w : query.winners()) {
            Long wid = (Long) w[0];
            Long gid = (Long) w[2];
            LocalDate month0 = (LocalDate) w[4];
            if (groupId != null && !groupId.equals(gid)) {
                continue;
            }
            if (!inPeriod(month0, year, month)) {
                continue;
            }
            BigDecimal[] rec = received.getOrDefault((Long) w[1], new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
            WinnerPayout p = payoutByWinner.get(wid);
            BigDecimal paid = p == null ? null : p.getAmountPaid();
            BigDecimal saving = paid == null ? null : rec[0].subtract(paid);
            rows.add(new WinnerRow(wid, (Long) w[1], gid, (String) w[3], month0, (String) w[5], (Integer) w[6],
                    rec[0], rec[1], paid, saving,
                    p == null ? null : p.getPaidOn(),
                    p == null ? null : p.getPaidByAdminId(),
                    p == null || p.getPaidByAdminId() == null ? null : names.get(p.getPaidByAdminId()),
                    p == null ? null : p.getNotes()));
        }
        rows.sort(Comparator.comparing(WinnerRow::monthStart).reversed().thenComparing(WinnerRow::groupName));
        return rows;
    }

    @Transactional(readOnly = true)
    public Summary summary(Long groupId, Integer year, Integer month) {
        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal fines = BigDecimal.ZERO;
        java.util.Set<Long> inScope = new java.util.HashSet<>();
        for (Object[] r : query.receivedPerCollection()) {
            if ((groupId != null && !groupId.equals(r[1])) || !inPeriod((LocalDate) r[3], year, month)) {
                continue;
            }
            inScope.add((Long) r[0]);
            collected = collected.add(bd(r[5]));
            fines = fines.add(bd(r[6]));
        }

        BigDecimal finePending = BigDecimal.ZERO;
        for (Object[] r : query.finePendingPerCollection()) {
            if ((groupId != null && !groupId.equals(r[1])) || !inPeriod((LocalDate) r[2], year, month)) {
                continue;
            }
            finePending = finePending.add(bd(r[3]));
        }

        BigDecimal paidToWinners = BigDecimal.ZERO;
        BigDecimal savings = BigDecimal.ZERO;
        int pending = 0;
        Map<Long, BigDecimal> paidOutByAdmin = new HashMap<>();
        Map<Long, WinnerPayout> payoutByWinner = new HashMap<>();
        for (WinnerPayout p : payouts.findAll()) {
            payoutByWinner.put(p.getWinnerId(), p);
        }
        // Per-admin "paid out" counts every payout in scope, tied to the winner's month and BC.
        for (WinnerRow w : winners(groupId, year, month)) {
            if (w.amountPaid() == null) {
                pending++;
                continue;
            }
            paidToWinners = paidToWinners.add(w.amountPaid());
            savings = savings.add(w.saving());
            if (w.paidByAdminId() != null) {
                paidOutByAdmin.merge(w.paidByAdminId(), w.amountPaid(), BigDecimal::add);
            }
        }

        Map<Long, BigDecimal> receivedByAdmin = new LinkedHashMap<>();
        Map<Long, String> names = adminNames();
        for (Object[] r : query.receivedPerCollectionAndAdmin()) {
            if (inScope.contains((Long) r[0])) {
                receivedByAdmin.merge((Long) r[1], bd(r[3]), BigDecimal::add);
            }
        }

        BigDecimal deposits = BigDecimal.ZERO;
        BigDecimal withdrawals = BigDecimal.ZERO;
        BigDecimal expenses = BigDecimal.ZERO;
        Map<Long, BigDecimal> entryByAdmin = new HashMap<>();
        if (groupId == null) { // manual entries do not belong to one BC
            for (OfficeEntry e : entries.findAll()) {
                if (!inPeriod(e.getEntryDate(), year, month)) {
                    continue;
                }
                switch (e.getEntryType()) {
                    case DEPOSIT -> deposits = deposits.add(e.getAmount());
                    case WITHDRAWAL -> withdrawals = withdrawals.add(e.getAmount());
                    case EXPENSE -> expenses = expenses.add(e.getAmount());
                }
                if (e.getHandledByAdminId() != null) {
                    BigDecimal signed = e.getEntryType().isIncoming() ? e.getAmount() : e.getAmount().negate();
                    entryByAdmin.merge(e.getHandledByAdminId(), signed, BigDecimal::add);
                }
            }
        }

        java.util.Set<Long> adminIds = new java.util.TreeSet<>();
        adminIds.addAll(receivedByAdmin.keySet());
        adminIds.addAll(paidOutByAdmin.keySet());
        adminIds.addAll(entryByAdmin.keySet());
        List<AdminMoney> byAdmin = new ArrayList<>();
        for (Long id : adminIds) {
            BigDecimal rec = receivedByAdmin.getOrDefault(id, BigDecimal.ZERO).add(entryByAdmin.getOrDefault(id, BigDecimal.ZERO));
            BigDecimal out = paidOutByAdmin.getOrDefault(id, BigDecimal.ZERO);
            byAdmin.add(new AdminMoney(id, names.getOrDefault(id, "Admin " + id), rec, out, rec.subtract(out)));
        }

        BigDecimal balance = collected.add(fines).add(deposits)
                .subtract(paidToWinners).subtract(withdrawals).subtract(expenses);
        int active = 0;
        int total = 0;
        for (Object[] g : query.groupCounts()) {
            int n = ((Number) g[1]).intValue();
            total += n;
            if (g[0] == com.bcmanager.group.GroupStatus.ACTIVE) {
                active += n;
            }
        }
        return new Summary(total, active, total - active, collected, paidToWinners, fines, finePending, savings,
                deposits, withdrawals, expenses, balance, pending, byAdmin);
    }

    @Transactional
    public WinnerRow savePayout(Long winnerId, PayoutRequest req) {
        com.bcmanager.winner.Winner winner = winnerRepository.findById(winnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Winner", winnerId));
        Long paidBy = req.paidByAdminId();
        if (paidBy == null) {
            paidBy = CurrentAdmin.find().map(p -> p.id()).orElse(null);
        }
        if (paidBy != null && !adminRepository.existsById(paidBy)) {
            throw new BadRequestException("The admin who paid was not found.");
        }
        WinnerPayout p = payouts.findByWinnerId(winnerId).orElseGet(WinnerPayout::new);
        p.setWinnerId(winnerId);
        p.setAmountPaid(req.amountPaid());
        p.setPaidOn(req.paidOn());
        p.setPaidByAdminId(paidBy);
        p.setNotes(blankToNull(req.notes()));
        payouts.save(p);
        winner.setPayoutAmount(req.amountPaid());
        audit.log("OFFICE_PAYOUT_SAVED", "Winner", winnerId, "amount=" + req.amountPaid());
        return winners(null, null, null).stream().filter(w -> w.winnerId().equals(winnerId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Winner", winnerId));
    }

    @Transactional
    public void deletePayout(Long winnerId) {
        payouts.findByWinnerId(winnerId).ifPresent(p -> {
            payouts.delete(p);
            audit.log("OFFICE_PAYOUT_REMOVED", "Winner", winnerId, "amount=" + p.getAmountPaid());
        });
    }

    /** Money received so far for one BC month (BC amount and fines kept apart), for the winner dialog. */
    @Transactional(readOnly = true)
    public OfficeDtos.Collected collected(Long collectionId) {
        for (Object[] r : query.receivedPerCollection()) {
            if (collectionId.equals(r[0])) {
                return new OfficeDtos.Collected(bd(r[5]), bd(r[6]));
            }
        }
        return new OfficeDtos.Collected(BigDecimal.ZERO, BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public List<EntryView> entries(Integer year, Integer month) {
        Map<Long, String> names = adminNames();
        List<EntryView> out = new ArrayList<>();
        for (OfficeEntry e : entries.findAll()) {
            if (inPeriod(e.getEntryDate(), year, month)) {
                out.add(new EntryView(e.getId(), e.getEntryType(), e.getAmount(), e.getEntryDate(),
                        e.getHandledByAdminId(),
                        e.getHandledByAdminId() == null ? null : names.get(e.getHandledByAdminId()),
                        e.getNotes(), e.getCreatedAt()));
            }
        }
        out.sort(Comparator.comparing(EntryView::entryDate).reversed().thenComparing(EntryView::id, Comparator.reverseOrder()));
        return out;
    }

    @Transactional
    public void addEntry(EntryRequest req) {
        Long by = req.handledByAdminId();
        if (by == null) {
            by = CurrentAdmin.find().map(p -> p.id()).orElse(null);
        }
        if (by != null && !adminRepository.existsById(by)) {
            throw new BadRequestException("The admin was not found.");
        }
        OfficeEntry e = new OfficeEntry();
        e.setEntryType(req.entryType());
        e.setAmount(req.amount());
        e.setEntryDate(req.entryDate());
        e.setHandledByAdminId(by);
        e.setNotes(req.notes().trim());
        entries.save(e);
        audit.log("OFFICE_ENTRY_ADDED", "OfficeEntry", e.getId(), req.entryType() + " " + req.amount());
    }

    @Transactional
    public void deleteEntry(Long id) {
        OfficeEntry e = entries.findById(id).orElseThrow(() -> new ResourceNotFoundException("Office entry", id));
        entries.delete(e);
        audit.log("OFFICE_ENTRY_REMOVED", "OfficeEntry", id, e.getEntryType() + " " + e.getAmount());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
