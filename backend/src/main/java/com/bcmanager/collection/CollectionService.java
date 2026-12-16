package com.bcmanager.collection;

import com.bcmanager.audit.AuditService;
import com.bcmanager.collection.dto.CollectionResponse;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.common.util.BcDates;
import com.bcmanager.group.BcGroup;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.member.Member;
import com.bcmanager.member.MemberRepository;
import com.bcmanager.member.MemberStatus;
import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.payment.PaymentStatus;
import com.bcmanager.settings.SettingService;
import com.bcmanager.winner.Winner;
import com.bcmanager.winner.WinnerRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owns the month-by-month lifecycle of a BC: creating each month with a payment row for every active member,
 * locking finished months, and keeping locked months untouched.
 */
@Service
public class CollectionService {

    private final CollectionRepository collectionRepository;
    private final GroupRepository groupRepository;
    private final MemberRepository memberRepository;
    private final PaymentRepository paymentRepository;
    private final WinnerRepository winnerRepository;
    private final SettingService settingService;
    private final AuditService auditService;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public CollectionService(CollectionRepository collectionRepository, GroupRepository groupRepository,
                             MemberRepository memberRepository, PaymentRepository paymentRepository,
                             WinnerRepository winnerRepository, SettingService settingService,
                             AuditService auditService, Clock clock, ApplicationEventPublisher events) {
        this.collectionRepository = collectionRepository;
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.paymentRepository = paymentRepository;
        this.winnerRepository = winnerRepository;
        this.settingService = settingService;
        this.auditService = auditService;
        this.clock = clock;
        this.events = events;
    }

    /** Creates every missing month from the first month up to {@code upTo} (never beyond the BC's last month). */
    @Transactional
    public int ensureCollectionsUpTo(Long groupId, YearMonth upTo) {
        BcGroup group = groupRepository.findById(groupId).orElseThrow(() -> new ResourceNotFoundException("BC group", groupId));
        if (group.getStatus() != GroupStatus.ACTIVE) {
            return 0;
        }
        List<Member> active = memberRepository.findByBcGroupIdAndStatusOrderBySeatNoAsc(groupId, MemberStatus.ACTIVE);
        int created = 0;
        for (YearMonth month : BcDates.months(YearMonth.from(group.getStartMonth()), group.getDurationMonths())) {
            if (month.isAfter(upTo)) {
                break;
            }
            if (!collectionRepository.existsByBcGroupIdAndMonthStart(groupId, month.atDay(1))) {
                createCollection(group, month, active);
                created++;
            }
        }
        return created;
    }

    /**
     * Starts the next month of the BC. Every active member is copied into it with their monthly amount and a
     * Pending payment. The month before it becomes read-only (and its Excel file is written). Winners of earlier
     * months stay in the history untouched.
     */
    @Transactional
    public CollectionResponse generateNext(Long groupId) {
        BcGroup group = groupRepository.findById(groupId).orElseThrow(() -> new ResourceNotFoundException("BC group", groupId));
        if (group.getStatus() != GroupStatus.ACTIVE) {
            throw new BusinessRuleException("Only an active BC can create new months.");
        }
        YearMonth start = YearMonth.from(group.getStartMonth());
        YearMonth last = start.plusMonths(group.getDurationMonths() - 1L);
        Optional<MonthlyCollection> previous = collectionRepository.findFirstByBcGroupIdOrderByMonthStartDesc(groupId);
        YearMonth next = previous.map(c -> YearMonth.from(c.getMonthStart()).plusMonths(1)).orElse(start);
        if (next.isAfter(last)) {
            throw new BusinessRuleException("All " + group.getDurationMonths() + " months of this BC already exist.");
        }
        List<Member> active = memberRepository.findByBcGroupIdAndStatusOrderBySeatNoAsc(groupId, MemberStatus.ACTIVE);
        MonthlyCollection created = createCollection(group, next, active);
        previous.filter(c -> c.getStatus() != CollectionStatus.LOCKED)
                .ifPresent(c -> lockInternal(c, "closed when the next month was started"));
        return toResponse(created, summaryFor(groupId), winnersByCollection(groupId));
    }

    private void lockInternal(MonthlyCollection c, String reason) {
        c.setStatus(CollectionStatus.LOCKED);
        c.setLockedAt(clock.instant());
        c.setManuallyUnlocked(false);
        collectionRepository.save(c);
        auditService.log("COLLECTION_LOCKED", "MonthlyCollection", c.getId(),
                c.getBcGroup().getName() + " " + YearMonth.from(c.getMonthStart()) + " " + reason);
        events.publishEvent(new MonthCompletedEvent(c.getId()));
    }

    private MonthlyCollection createCollection(BcGroup group, YearMonth month, List<Member> activeMembers) {
        MonthlyCollection c = new MonthlyCollection();
        c.setBcGroup(group);
        c.setMonthStart(month.atDay(1));
        c.setBcDate(BcDates.dateInMonth(month, group.getBcDay()));
        c.setDueDate(BcDates.dateInMonth(month, group.getDueDay()));
        c.setStatus(CollectionStatus.OPEN);
        c.setManuallyUnlocked(false);
        MonthlyCollection saved = collectionRepository.save(c);
        List<Payment> payments = new ArrayList<>(activeMembers.size());
        for (Member m : activeMembers) {
            payments.add(newPayment(saved, m));
        }
        paymentRepository.saveAll(payments);
        auditService.log("COLLECTION_CREATED", "MonthlyCollection", saved.getId(),
                group.getName() + " " + month + ", " + payments.size() + " members");
        return saved;
    }

    private Payment newPayment(MonthlyCollection collection, Member member) {
        Payment p = new Payment();
        p.setCollection(collection);
        p.setMember(member);
        p.setAmountDue(member.getMonthlyAmount());
        p.setAmountPaid(BigDecimal.ZERO);
        p.setStatus(PaymentStatus.PENDING);
        return p;
    }

    /** A member who joins later gets a pending payment in every month that is still open. */
    @Transactional
    public void addMemberToOpenCollections(Member member) {
        for (MonthlyCollection c : collectionRepository.findOpenForGroup(member.getBcGroup().getId())) {
            if (!paymentRepository.existsByCollectionIdAndMemberId(c.getId(), member.getId())) {
                paymentRepository.save(newPayment(c, member));
            }
        }
    }

    /** After the BC or due day changes, only months that have not started yet are moved. Earlier months stay as they were. */
    @Transactional
    public void rescheduleFutureMonths(BcGroup group) {
        LocalDate firstOfCurrent = YearMonth.now(clock).atDay(1);
        for (MonthlyCollection c : collectionRepository.findOpenFrom(group.getId(), firstOfCurrent)) {
            YearMonth month = YearMonth.from(c.getMonthStart());
            c.setBcDate(BcDates.dateInMonth(month, group.getBcDay()));
            c.setDueDate(BcDates.dateInMonth(month, group.getDueDay()));
            collectionRepository.save(c);
        }
    }

    /** Locks every finished month, unless an admin deliberately unlocked it. Returns how many were locked. */
    @Transactional
    public int lockPastMonths() {
        if (!settingService.getBoolean(SettingService.AUTO_LOCK)) {
            return 0;
        }
        List<MonthlyCollection> lockable = collectionRepository.findLockable(YearMonth.now(clock).atDay(1));
        Instant now = clock.instant();
        for (MonthlyCollection c : lockable) {
            c.setStatus(CollectionStatus.LOCKED);
            c.setLockedAt(now);
        }
        collectionRepository.saveAll(lockable);
        if (!lockable.isEmpty()) {
            auditService.log("COLLECTIONS_AUTO_LOCKED", "MonthlyCollection", null, lockable.size() + " finished months locked");
            lockable.forEach(c -> events.publishEvent(new MonthCompletedEvent(c.getId())));
        }
        return lockable.size();
    }

    @Transactional
    public CollectionResponse lock(Long id) {
        MonthlyCollection c = find(id);
        lockInternal(c, "locked by an admin");
        return toResponse(c, summaryFor(c.getBcGroup().getId()), winnersByCollection(c.getBcGroup().getId()));
    }

    @Transactional
    public CollectionResponse unlock(Long id) {
        MonthlyCollection c = find(id);
        c.setStatus(CollectionStatus.OPEN);
        c.setLockedAt(null);
        c.setManuallyUnlocked(true);
        collectionRepository.save(c);
        auditService.log("COLLECTION_UNLOCKED", "MonthlyCollection", id, c.getBcGroup().getName() + " " + YearMonth.from(c.getMonthStart()));
        return toResponse(c, summaryFor(c.getBcGroup().getId()), winnersByCollection(c.getBcGroup().getId()));
    }

    @Transactional(readOnly = true)
    public List<CollectionResponse> listForGroup(Long groupId) {
        if (!groupRepository.existsById(groupId)) {
            throw new ResourceNotFoundException("BC group", groupId);
        }
        Map<Long, Winner> winners = winnersByCollection(groupId);
        List<MonthlyCollection> all = collectionRepository.findByBcGroupIdOrderByMonthStartAsc(groupId);
        Map<Long, Object[]> summary = summaryFor(groupId);
        List<CollectionResponse> result = new ArrayList<>(all.size());
        for (MonthlyCollection c : all) {
            result.add(toResponse(c, summary, winners));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public CollectionResponse get(Long id) {
        MonthlyCollection c = find(id);
        Long groupId = c.getBcGroup().getId();
        return toResponse(c, summaryFor(groupId), winnersByCollection(groupId));
    }

    private MonthlyCollection find(Long id) {
        return collectionRepository.findDetailedById(id).orElseThrow(() -> new ResourceNotFoundException("Month", id));
    }

    /** collectionId to [paidCount, paidAmount, pendingCount, pendingAmount]. */
    private Map<Long, Object[]> summaryFor(Long groupId) {
        Map<Long, Object[]> map = new HashMap<>();
        for (Object[] row : paymentRepository.statsByGroup(groupId, PaymentStatus.PAID)) {
            Long cid = ((Number) row[0]).longValue();
            map.put(cid, new Object[]{((Number) row[1]).longValue(), toBig(row[3]), 0L, BigDecimal.ZERO});
        }
        for (Object[] row : paymentRepository.statsByGroup(groupId, PaymentStatus.PENDING)) {
            Long cid = ((Number) row[0]).longValue();
            Object[] existing = map.computeIfAbsent(cid, k -> new Object[]{0L, BigDecimal.ZERO, 0L, BigDecimal.ZERO});
            existing[2] = ((Number) row[1]).longValue();
            existing[3] = toBig(row[2]);
        }
        return map;
    }

    private Map<Long, Winner> winnersByCollection(Long groupId) {
        Map<Long, Winner> map = new HashMap<>();
        for (Winner w : winnerRepository.findByBcGroupIdOrderByCollectionMonthStartAsc(groupId)) {
            map.put(w.getCollection().getId(), w);
        }
        return map;
    }

    private CollectionResponse toResponse(MonthlyCollection c, Map<Long, Object[]> summary, Map<Long, Winner> winners) {
        Object[] s = summary.getOrDefault(c.getId(), new Object[]{0L, BigDecimal.ZERO, 0L, BigDecimal.ZERO});
        Winner w = winners.get(c.getId());
        return new CollectionResponse(c.getId(), c.getBcGroup().getId(), c.getBcGroup().getName(),
                YearMonth.from(c.getMonthStart()), c.getBcDate(), c.getDueDate(), c.getStatus(),
                (Long) s[0], (Long) s[2], (BigDecimal) s[1], (BigDecimal) s[3],
                w == null ? null : w.getMember().getId(), w == null ? null : w.getMember().getName(),
                w == null ? null : w.getMember().getSeatNo());
    }

    private static BigDecimal toBig(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value instanceof BigDecimal b ? b : new BigDecimal(value.toString());
    }
}
