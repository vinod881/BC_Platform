package com.bcmanager.group;

import com.bcmanager.audit.AuditService;
import com.bcmanager.collection.CollectionRepository;
import com.bcmanager.collection.CollectionService;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ConflictException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.common.util.TextUtils;
import com.bcmanager.common.web.PageResponse;
import com.bcmanager.common.web.Spec;
import com.bcmanager.group.dto.GroupOption;
import com.bcmanager.group.dto.GroupRequest;
import com.bcmanager.group.dto.GroupResponse;
import com.bcmanager.group.dto.GroupSummary;
import com.bcmanager.member.MemberRepository;
import com.bcmanager.member.MemberStatus;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.winner.WinnerRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GroupService {

    private static final Map<GroupStatus, Set<GroupStatus>> TRANSITIONS = Map.of(
            GroupStatus.ACTIVE, Set.of(GroupStatus.CLOSED),
            GroupStatus.CLOSED, Set.of(GroupStatus.ACTIVE, GroupStatus.ARCHIVED),
            GroupStatus.ARCHIVED, Set.of(GroupStatus.CLOSED));

    private final GroupRepository groupRepository;
    private final MemberRepository memberRepository;
    private final CollectionRepository collectionRepository;
    private final PaymentRepository paymentRepository;
    private final WinnerRepository winnerRepository;
    private final CollectionService collectionService;
    private final GroupMapper mapper;
    private final AuditService auditService;
    private final Clock clock;

    public GroupService(GroupRepository groupRepository, MemberRepository memberRepository,
                        CollectionRepository collectionRepository, PaymentRepository paymentRepository,
                        WinnerRepository winnerRepository, CollectionService collectionService, GroupMapper mapper,
                        AuditService auditService, Clock clock) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.collectionRepository = collectionRepository;
        this.paymentRepository = paymentRepository;
        this.winnerRepository = winnerRepository;
        this.collectionService = collectionService;
        this.mapper = mapper;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<GroupResponse> list(String q, GroupStatus status, int page, int size) {
        Specification<BcGroup> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                ps.add(Spec.containsIgnoreCase(cb, root.get("name"), q.trim()));
            }
            if (status != null) {
                ps.add(cb.equal(root.get("status"), status));
            } else {
                ps.add(cb.notEqual(root.get("status"), GroupStatus.ARCHIVED));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Pageable pageable = PageResponse.pageable(page, size, Sort.by("name"));
        Page<BcGroup> result = groupRepository.findAll(spec, pageable);
        Map<Long, Long> counts = memberCounts();
        return PageResponse.of(result, g -> mapper.toResponse(g, counts.getOrDefault(g.getId(), 0L)));
    }

    @Transactional(readOnly = true)
    public List<GroupOption> options() {
        return groupRepository.findByStatusNotOrderByNameAsc(GroupStatus.ARCHIVED).stream().map(mapper::toOption).toList();
    }

    @Transactional(readOnly = true)
    public GroupResponse get(Long id) {
        BcGroup g = find(id);
        return mapper.toResponse(g, memberRepository.countByBcGroupId(id));
    }

    @Transactional
    public GroupResponse create(GroupRequest request) {
        String name = request.name().trim();
        if (groupRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A BC named '" + name + "' already exists.");
        }
        checkDays(request);
        BcGroup g = new BcGroup();
        apply(g, request, name);
        g.setStatus(GroupStatus.ACTIVE);
        BcGroup saved = groupRepository.save(g);
        YearMonth now = YearMonth.now(clock);
        YearMonth upTo = request.startMonth().isAfter(now) ? request.startMonth() : now;
        collectionService.ensureCollectionsUpTo(saved.getId(), upTo);
        auditService.log("GROUP_CREATED", "BcGroup", saved.getId(), name + ", " + request.seats() + " seats, "
                + request.monthlyAmount() + " per month, " + request.durationMonths() + " months");
        return mapper.toResponse(saved, 0);
    }

    @Transactional
    public GroupResponse update(Long id, GroupRequest request) {
        BcGroup g = find(id);
        if (g.getStatus() != GroupStatus.ACTIVE) {
            throw new BusinessRuleException("Reopen this BC before editing it.");
        }
        String name = request.name().trim();
        if (groupRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("A BC named '" + name + "' already exists.");
        }
        checkDays(request);
        long generated = collectionRepository.countByBcGroupId(id);
        if (generated > 0) {
            if (!YearMonth.from(g.getStartMonth()).equals(request.startMonth())) {
                throw new BusinessRuleException("The first month cannot change once months have been created.");
            }
            if (request.durationMonths() < generated) {
                throw new BusinessRuleException("The BC already has " + generated + " months, so the duration cannot be shorter.");
            }
        }
        long members = memberRepository.countByBcGroupId(id);
        if (request.seats() < members) {
            throw new BusinessRuleException("The BC already has " + members + " members, so it cannot have fewer seats.");
        }
        boolean daysChanged = g.getBcDay() != request.bcDay() || g.getDueDay() != request.dueDay();
        apply(g, request, name);
        BcGroup saved = groupRepository.save(g);
        if (daysChanged) {
            collectionService.rescheduleFutureMonths(saved);
        }
        auditService.log("GROUP_UPDATED", "BcGroup", id, name);
        return mapper.toResponse(saved, members);
    }

    @Transactional
    public GroupResponse close(Long id) {
        return changeStatus(id, GroupStatus.CLOSED);
    }

    @Transactional
    public GroupResponse reopen(Long id) {
        return changeStatus(id, GroupStatus.ACTIVE);
    }

    @Transactional
    public GroupResponse archive(Long id) {
        return changeStatus(id, GroupStatus.ARCHIVED);
    }

    @Transactional
    public GroupResponse unarchive(Long id) {
        return changeStatus(id, GroupStatus.CLOSED);
    }

    @Transactional(readOnly = true)
    public GroupSummary summary(Long id) {
        BcGroup g = find(id);
        BigDecimal collected = paymentRepository.sumPaidForGroup(id);
        BigDecimal pending = paymentRepository.sumPendingForGroupUpTo(id, YearMonth.now(clock).atDay(1));
        return new GroupSummary(id, g.getName(), collected == null ? BigDecimal.ZERO : collected,
                pending == null ? BigDecimal.ZERO : pending, (int) collectionRepository.countByBcGroupId(id),
                g.getDurationMonths(), winnerRepository.countByBcGroupId(id),
                memberRepository.countByBcGroupIdAndStatus(id, MemberStatus.ACTIVE), g.getSeats());
    }

    private GroupResponse changeStatus(Long id, GroupStatus target) {
        BcGroup g = find(id);
        if (!TRANSITIONS.getOrDefault(g.getStatus(), Set.of()).contains(target)) {
            throw new BusinessRuleException("A " + g.getStatus().name().toLowerCase() + " BC cannot become "
                    + target.name().toLowerCase() + ".");
        }
        g.setStatus(target);
        g.setClosedAt(target == GroupStatus.ACTIVE ? null : (g.getClosedAt() == null ? clock.instant() : g.getClosedAt()));
        BcGroup saved = groupRepository.save(g);
        auditService.log("GROUP_" + target.name(), "BcGroup", id, saved.getName());
        return mapper.toResponse(saved, memberRepository.countByBcGroupId(id));
    }

    private void apply(BcGroup g, GroupRequest r, String name) {
        g.setName(name);
        g.setMonthlyAmount(r.monthlyAmount().setScale(2, java.math.RoundingMode.HALF_UP));
        g.setSeats(r.seats());
        g.setDurationMonths(r.durationMonths());
        g.setStartMonth(r.startMonth().atDay(1));
        g.setBcDay(r.bcDay());
        g.setDueDay(r.dueDay());
        g.setNotes(TextUtils.trimToNull(r.notes()));
    }

    private static void checkDays(GroupRequest r) {
        if (r.dueDay() < r.bcDay()) {
            throw new BadRequestException("The last day to pay cannot be before the BC day.");
        }
    }

    private BcGroup find(Long id) {
        return groupRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("BC group", id));
    }

    private Map<Long, Long> memberCounts() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : memberRepository.countsPerGroup()) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return counts;
    }
}
