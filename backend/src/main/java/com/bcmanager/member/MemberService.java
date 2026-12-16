package com.bcmanager.member;

import com.bcmanager.audit.AuditService;
import com.bcmanager.collection.CollectionService;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.common.util.PhoneUtils;
import com.bcmanager.common.util.TextUtils;
import com.bcmanager.common.web.PageResponse;
import com.bcmanager.common.web.Spec;
import com.bcmanager.group.BcGroup;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.member.dto.MemberRequest;
import com.bcmanager.member.dto.MemberResponse;
import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.winner.WinnerRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {

    private final MemberRepository memberRepository;
    private final GroupRepository groupRepository;
    private final PaymentRepository paymentRepository;
    private final WinnerRepository winnerRepository;
    private final CollectionService collectionService;
    private final MemberMapper mapper;
    private final AuditService auditService;
    private final Clock clock;

    public MemberService(MemberRepository memberRepository, GroupRepository groupRepository,
                         PaymentRepository paymentRepository, WinnerRepository winnerRepository,
                         CollectionService collectionService, MemberMapper mapper, AuditService auditService,
                         Clock clock) {
        this.memberRepository = memberRepository;
        this.groupRepository = groupRepository;
        this.paymentRepository = paymentRepository;
        this.winnerRepository = winnerRepository;
        this.collectionService = collectionService;
        this.mapper = mapper;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<MemberResponse> list(Long groupId, String q, MemberStatus status, int page, int size) {
        requireGroup(groupId);
        Specification<Member> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("bcGroup").get("id"), groupId));
            if (status != null) {
                ps.add(cb.equal(root.get("status"), status));
            }
            if (q != null && !q.isBlank()) {
                String text = q.trim();
                List<Predicate> any = new ArrayList<>();
                any.add(Spec.containsIgnoreCase(cb, root.get("name"), text));
                any.add(Spec.containsIgnoreCase(cb, root.get("phone"), text));
                if (text.matches("\\d{1,3}")) {
                    any.add(cb.equal(root.get("seatNo"), Integer.parseInt(text)));
                }
                ps.add(cb.or(any.toArray(new Predicate[0])));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Pageable pageable = PageResponse.pageable(page, size, Sort.by("seatNo"));
        Page<Member> result = memberRepository.findAll(spec, pageable);
        Set<Long> winners = new HashSet<>(winnerRepository.memberIdsForGroup(groupId));
        return PageResponse.of(result, m -> mapper.toResponse(m, winners.contains(m.getId())));
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listAll(Long groupId) {
        requireGroup(groupId);
        Set<Long> winners = new HashSet<>(winnerRepository.memberIdsForGroup(groupId));
        return memberRepository.findByBcGroupIdOrderBySeatNoAsc(groupId).stream()
                .map(m -> mapper.toResponse(m, winners.contains(m.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public MemberResponse get(Long id) {
        Member m = find(id);
        return mapper.toResponse(m, winnerRepository.existsByMemberId(id));
    }

    @Transactional
    public MemberResponse create(Long groupId, MemberRequest request) {
        BcGroup group = requireGroup(groupId);
        if (group.getStatus() != GroupStatus.ACTIVE) {
            throw new BusinessRuleException("Members can only be added to an active BC.");
        }
        long taken = memberRepository.countByBcGroupId(groupId);
        if (taken >= group.getSeats()) {
            throw new BusinessRuleException("All " + group.getSeats() + " seats of this BC are taken.");
        }
        Member m = new Member();
        m.setBcGroup(group);
        m.setSeatNo(chooseSeat(group, request.seatNo()));
        m.setName(request.name().trim());
        m.setPhone(cleanPhone(request.phone()));
        m.setEmail(TextUtils.trimToNull(request.email()));
        m.setLanguage(cleanLanguage(request.language()));
        m.setDetails(TextUtils.trimToNull(request.details()));
        m.setMonthlyAmount(scaled(request.monthlyAmount() == null ? group.getMonthlyAmount() : request.monthlyAmount()));
        m.setJoiningDate(request.joiningDate() == null ? LocalDate.now(clock) : request.joiningDate());
        m.setStatus(request.status() == null ? MemberStatus.ACTIVE : request.status());
        Member saved = memberRepository.save(m);
        if (saved.getStatus() == MemberStatus.ACTIVE) {
            collectionService.addMemberToOpenCollections(saved);
        }
        auditService.log("MEMBER_CREATED", "Member", saved.getId(),
                group.getName() + ": seat " + saved.getSeatNo() + " " + saved.getName());
        return mapper.toResponse(saved, false);
    }

    @Transactional
    public MemberResponse update(Long id, MemberRequest request) {
        Member m = find(id);
        if (m.getBcGroup().getStatus() != GroupStatus.ACTIVE) {
            throw new BusinessRuleException("Reopen the BC before editing its members.");
        }
        if (request.seatNo() != null && request.seatNo() != m.getSeatNo()) {
            if (request.seatNo() > m.getBcGroup().getSeats()) {
                throw new BadRequestException("The seat number cannot be more than " + m.getBcGroup().getSeats() + ".");
            }
            if (memberRepository.seatNumbers(m.getBcGroup().getId()).contains(request.seatNo())) {
                throw new BusinessRuleException("Seat " + request.seatNo() + " is already taken.");
            }
            m.setSeatNo(request.seatNo());
        }
        BigDecimal oldAmount = m.getMonthlyAmount();
        MemberStatus oldStatus = m.getStatus();
        m.setName(request.name().trim());
        m.setPhone(cleanPhone(request.phone()));
        m.setEmail(TextUtils.trimToNull(request.email()));
        m.setLanguage(cleanLanguage(request.language()));
        m.setDetails(TextUtils.trimToNull(request.details()));
        if (request.monthlyAmount() != null) {
            m.setMonthlyAmount(scaled(request.monthlyAmount()));
        }
        if (request.joiningDate() != null) {
            m.setJoiningDate(request.joiningDate());
        }
        if (request.status() != null) {
            m.setStatus(request.status());
        }
        Member saved = memberRepository.save(m);
        if (saved.getMonthlyAmount().compareTo(oldAmount) != 0) {
            // Only unpaid payments in months that are still open follow the new amount. Paid and locked months keep theirs.
            LocalDate from = YearMonth.now(clock).atDay(1);
            for (Payment p : paymentRepository.findPendingInOpenMonths(id, from)) {
                // A fine that was already added stays on top of the new base amount.
                p.setAmountDue(saved.getMonthlyAmount().add(p.getFineAmount()));
                paymentRepository.save(p);
            }
        }
        if (oldStatus == MemberStatus.INACTIVE && saved.getStatus() == MemberStatus.ACTIVE) {
            collectionService.addMemberToOpenCollections(saved);
        }
        auditService.log("MEMBER_UPDATED", "Member", id, "seat " + saved.getSeatNo() + " " + saved.getName()
                + ", status=" + saved.getStatus());
        return mapper.toResponse(saved, winnerRepository.existsByMemberId(id));
    }

    @Transactional
    public void delete(Long id) {
        Member m = find(id);
        if (m.getBcGroup().getStatus() != GroupStatus.ACTIVE) {
            throw new BusinessRuleException("Reopen the BC before removing its members.");
        }
        if (winnerRepository.existsByMemberId(id)) {
            throw new BusinessRuleException("This member has won a month. Set them to Inactive instead of deleting.");
        }
        if (paymentRepository.countPaidForMember(id) > 0) {
            throw new BusinessRuleException("This member has payments on record. Set them to Inactive instead of deleting.");
        }
        if (paymentRepository.countInLockedMonths(id) > 0) {
            throw new BusinessRuleException("This member appears in locked months. Set them to Inactive instead of deleting.");
        }
        paymentRepository.deleteAllForMember(id);
        memberRepository.delete(m);
        auditService.log("MEMBER_DELETED", "Member", id, m.getBcGroup().getName() + ": seat " + m.getSeatNo() + " " + m.getName());
    }

    private int chooseSeat(BcGroup group, Integer requested) {
        List<Integer> used = memberRepository.seatNumbers(group.getId());
        if (requested != null) {
            if (requested > group.getSeats()) {
                throw new BadRequestException("The seat number cannot be more than " + group.getSeats() + ".");
            }
            if (used.contains(requested)) {
                throw new BusinessRuleException("Seat " + requested + " is already taken.");
            }
            return requested;
        }
        for (int seat = 1; seat <= group.getSeats(); seat++) {
            if (!used.contains(seat)) {
                return seat;
            }
        }
        throw new BusinessRuleException("All " + group.getSeats() + " seats of this BC are taken.");
    }

    private static String cleanLanguage(String raw) {
        String value = TextUtils.trimToNull(raw);
        return value == null ? null : value.toUpperCase(java.util.Locale.ENGLISH);
    }

    private static String cleanPhone(String raw) {
        String phone = PhoneUtils.normalize(raw);
        if (phone == null) {
            return null;
        }
        if (!PhoneUtils.isValid(phone)) {
            throw new BadRequestException("The phone number must be exactly 10 digits.");
        }
        return phone;
    }

    private static BigDecimal scaled(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private BcGroup requireGroup(Long groupId) {
        return groupRepository.findById(groupId).orElseThrow(() -> new ResourceNotFoundException("BC group", groupId));
    }

    private Member find(Long id) {
        return memberRepository.findDetailedById(id).orElseThrow(() -> new ResourceNotFoundException("Member", id));
    }
}
