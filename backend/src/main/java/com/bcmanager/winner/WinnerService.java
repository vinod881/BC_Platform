package com.bcmanager.winner;

import com.bcmanager.admin.AdminRepository;
import com.bcmanager.audit.AuditService;
import com.bcmanager.auth.CurrentAdmin;
import com.bcmanager.collection.CollectionRepository;
import com.bcmanager.collection.CollectionStatus;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ConflictException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.common.util.TextUtils;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.member.Member;
import com.bcmanager.member.MemberRepository;
import com.bcmanager.member.MemberStatus;
import com.bcmanager.office.WinnerPayout;
import com.bcmanager.office.WinnerPayoutRepository;
import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.payment.PaymentStatus;
import com.bcmanager.winner.dto.EligibleMember;
import com.bcmanager.winner.dto.WinnerRequest;
import com.bcmanager.winner.dto.WinnerResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WinnerService {

    private final WinnerRepository winnerRepository;
    private final CollectionRepository collectionRepository;
    private final MemberRepository memberRepository;
    private final PaymentRepository paymentRepository;
    private final GroupRepository groupRepository;
    private final AdminRepository adminRepository;
    private final AuditService auditService;
    private final org.springframework.context.ApplicationEventPublisher events;
    private final WinnerPayoutRepository payoutRepository;

    public WinnerService(WinnerRepository winnerRepository, CollectionRepository collectionRepository,
                         MemberRepository memberRepository, PaymentRepository paymentRepository,
                         GroupRepository groupRepository, AdminRepository adminRepository, AuditService auditService,
                         org.springframework.context.ApplicationEventPublisher events,
                         WinnerPayoutRepository payoutRepository) {
        this.events = events;
        this.payoutRepository = payoutRepository;
        this.winnerRepository = winnerRepository;
        this.collectionRepository = collectionRepository;
        this.memberRepository = memberRepository;
        this.paymentRepository = paymentRepository;
        this.groupRepository = groupRepository;
        this.adminRepository = adminRepository;
        this.auditService = auditService;
    }

    @Transactional
    public WinnerResponse select(Long collectionId, WinnerRequest request) {
        MonthlyCollection collection = openCollection(collectionId);
        if (winnerRepository.findByCollectionId(collectionId).isPresent()) {
            throw new ConflictException("This month already has a winner. Remove the winner first to choose another.");
        }
        Member member = memberRepository.findDetailedById(request.memberId())
                .orElseThrow(() -> new ResourceNotFoundException("Member", request.memberId()));
        Long groupId = collection.getBcGroup().getId();
        if (!member.getBcGroup().getId().equals(groupId)) {
            throw new BusinessRuleException("That member does not belong to this BC.");
        }
        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessRuleException("An inactive member cannot be chosen as the winner.");
        }
        if (winnerRepository.existsByBcGroupIdAndMemberId(groupId, member.getId())) {
            throw new ConflictException(member.getName() + " (seat " + member.getSeatNo() + ") has already won this BC.");
        }
        BigDecimal payout = paymentRepository.sumPaidForCollection(collectionId);
        Winner winner = new Winner();
        winner.setBcGroup(collection.getBcGroup());
        winner.setCollection(collection);
        winner.setMember(member);
        winner.setPayoutAmount(payout == null ? BigDecimal.ZERO : payout);
        winner.setNotes(TextUtils.trimToNull(request.notes()));
        CurrentAdmin.find().flatMap(p -> adminRepository.findById(p.id())).ifPresent(winner::setSelectedBy);
        if (request.amountPaid() != null) {
            winner.setPayoutAmount(request.amountPaid());
        }
        Winner saved = winnerRepository.save(winner);
        savePayout(saved, request);
        auditService.log("WINNER_SELECTED", "Winner", saved.getId(),
                collection.getBcGroup().getName() + " " + YearMonth.from(collection.getMonthStart()) + ": seat "
                        + member.getSeatNo() + " " + member.getName());
        // The announcement to every member is queued right after this transaction commits.
        events.publishEvent(new WinnerSelectedEvent(saved.getId()));
        return toResponse(saved);
    }

    /** Changes the winner's details, and above all the amount really paid; every office total follows from it. */
    @Transactional
    public WinnerResponse update(Long collectionId, WinnerRequest request) {
        MonthlyCollection collection = openCollection(collectionId);
        Winner winner = winnerRepository.findByCollectionId(collectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Winner for month", collectionId));
        if (request.amountPaid() == null) {
            throw new BadRequestException("Enter the amount paid to the winner.");
        }
        if (!winner.getMember().getId().equals(request.memberId())) {
            Member member = memberRepository.findDetailedById(request.memberId())
                    .orElseThrow(() -> new ResourceNotFoundException("Member", request.memberId()));
            Long groupId = collection.getBcGroup().getId();
            if (!member.getBcGroup().getId().equals(groupId)) {
                throw new BusinessRuleException("That member does not belong to this BC.");
            }
            if (member.getStatus() != MemberStatus.ACTIVE) {
                throw new BusinessRuleException("An inactive member cannot be chosen as the winner.");
            }
            if (winnerRepository.existsByBcGroupIdAndMemberId(groupId, member.getId())) {
                throw new ConflictException(member.getName() + " (seat " + member.getSeatNo() + ") has already won this BC.");
            }
            winner.setMember(member);
        }
        winner.setNotes(TextUtils.trimToNull(request.notes()));
        winner.setPayoutAmount(request.amountPaid());
        Winner saved = winnerRepository.save(winner);
        savePayout(saved, request);
        auditService.log("WINNER_UPDATED", "Winner", saved.getId(),
                collection.getBcGroup().getName() + " " + YearMonth.from(collection.getMonthStart()) + ": seat "
                        + saved.getMember().getSeatNo() + " " + saved.getMember().getName() + ", paid " + request.amountPaid());
        return toResponse(saved);
    }

    /** Stores (or replaces) what the office paid this winner. Does nothing when no amount was given. */
    private void savePayout(Winner winner, WinnerRequest request) {
        if (request.amountPaid() == null) {
            return;
        }
        Long paidBy = request.paidByAdminId();
        if (paidBy == null) {
            paidBy = CurrentAdmin.find().map(p -> p.id()).orElse(null);
        }
        if (paidBy != null && !adminRepository.existsById(paidBy)) {
            throw new BadRequestException("The admin who paid the winner was not found.");
        }
        WinnerPayout payout = payoutRepository.findByWinnerId(winner.getId()).orElseGet(WinnerPayout::new);
        payout.setWinnerId(winner.getId());
        payout.setAmountPaid(request.amountPaid());
        payout.setPaidOn(request.paidOn() != null ? request.paidOn() : LocalDate.now());
        payout.setPaidByAdminId(paidBy);
        payout.setNotes(TextUtils.trimToNull(request.notes()));
        payoutRepository.save(payout);
    }

    @Transactional
    public void remove(Long collectionId) {
        MonthlyCollection collection = openCollection(collectionId);
        Winner winner = winnerRepository.findByCollectionId(collectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Winner for month", collectionId));
        winnerRepository.delete(winner);
        auditService.log("WINNER_REMOVED", "Winner", winner.getId(),
                collection.getBcGroup().getName() + " " + YearMonth.from(collection.getMonthStart()) + ": seat "
                        + winner.getMember().getSeatNo() + " " + winner.getMember().getName());
    }

    @Transactional(readOnly = true)
    public List<WinnerResponse> listForGroup(Long groupId) {
        if (!groupRepository.existsById(groupId)) {
            throw new ResourceNotFoundException("BC group", groupId);
        }
        return winnerRepository.findByBcGroupIdOrderByCollectionMonthStartAsc(groupId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<EligibleMember> eligible(Long collectionId) {
        MonthlyCollection collection = collectionRepository.findDetailedById(collectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Month", collectionId));
        Long groupId = collection.getBcGroup().getId();
        Set<Long> already = new HashSet<>(winnerRepository.memberIdsForGroup(groupId));
        Map<Long, Boolean> paid = new HashMap<>();
        for (Payment p : paymentRepository.findForCollection(collectionId)) {
            paid.put(p.getMember().getId(), p.getStatus() == PaymentStatus.PAID);
        }
        return memberRepository.findByBcGroupIdAndStatusOrderBySeatNoAsc(groupId, MemberStatus.ACTIVE).stream()
                .map(m -> new EligibleMember(m.getId(), m.getSeatNo(), m.getName(), paid.getOrDefault(m.getId(), false),
                        already.contains(m.getId())))
                .toList();
    }

    private MonthlyCollection openCollection(Long collectionId) {
        MonthlyCollection collection = collectionRepository.findDetailedById(collectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Month", collectionId));
        if (collection.getBcGroup().getStatus() != GroupStatus.ACTIVE) {
            throw new BusinessRuleException("This BC is not active, so its winners cannot be changed.");
        }
        if (collection.getStatus() == CollectionStatus.LOCKED) {
            throw new BusinessRuleException("This month is locked. A super admin can unlock it to make a correction.");
        }
        return collection;
    }

    private WinnerResponse toResponse(Winner w) {
        Member m = w.getMember();
        BigDecimal total = paymentRepository.sumPaidUpTo(m.getId(), w.getCollection().getMonthStart());
        return new WinnerResponse(w.getId(), w.getBcGroup().getId(), w.getCollection().getId(),
                YearMonth.from(w.getCollection().getMonthStart()), m.getId(), m.getSeatNo(), m.getName(), m.getPhone(),
                w.getPayoutAmount(), total == null ? BigDecimal.ZERO : total,
                w.getSelectedBy() == null ? null : w.getSelectedBy().getFullName(), w.getNotes(), w.getCreatedAt());
    }
}
