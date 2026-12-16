package com.bcmanager.payment;

import com.bcmanager.admin.Admin;
import com.bcmanager.admin.AdminRepository;
import com.bcmanager.audit.AuditService;
import com.bcmanager.auth.CurrentAdmin;
import com.bcmanager.collection.CollectionRepository;
import com.bcmanager.collection.CollectionStatus;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.common.web.PageResponse;
import com.bcmanager.common.web.Spec;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.member.Member;
import com.bcmanager.member.MemberRepository;
import com.bcmanager.payment.dto.PaymentResponse;
import com.bcmanager.payment.dto.UpdatePaymentRequest;
import com.bcmanager.common.util.TextUtils;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final CollectionRepository collectionRepository;
    private final MemberRepository memberRepository;
    private final AdminRepository adminRepository;
    private final PaymentMapper mapper;
    private final AuditService auditService;
    private final Clock clock;

    public PaymentService(PaymentRepository paymentRepository, CollectionRepository collectionRepository,
                          MemberRepository memberRepository, AdminRepository adminRepository, PaymentMapper mapper,
                          AuditService auditService, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.collectionRepository = collectionRepository;
        this.memberRepository = memberRepository;
        this.adminRepository = adminRepository;
        this.mapper = mapper;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentResponse> listForCollection(Long collectionId, String q, PaymentStatus status,
                                                           boolean lateOnly, int page, int size) {
        if (!collectionRepository.existsById(collectionId)) {
            throw new ResourceNotFoundException("Month", collectionId);
        }
        Specification<Payment> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            Join<Payment, MonthlyCollection> c = root.join("collection");
            Join<Payment, Member> m = root.join("member");
            ps.add(cb.equal(c.get("id"), collectionId));
            if (status != null) {
                ps.add(cb.equal(root.get("status"), status));
            }
            if (lateOnly) {
                ps.add(cb.equal(root.get("status"), PaymentStatus.PAID));
                ps.add(cb.greaterThan(root.<LocalDate>get("paidDate"), c.<LocalDate>get("dueDate")));
            }
            addSearch(ps, cb, m, q);
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Pageable pageable = PageResponse.pageable(page, size, Sort.by("member.seatNo"));
        Page<Payment> result = paymentRepository.findAll(spec, pageable);
        LocalDate today = LocalDate.now(clock);
        return PageResponse.of(result, p -> mapper.toResponse(p, today));
    }

    /** Every unpaid payment, oldest due date first. */
    @Transactional(readOnly = true)
    public PageResponse<PaymentResponse> listPending(Long groupId, String q, boolean overdueOnly, int page, int size) {
        LocalDate today = LocalDate.now(clock);
        Specification<Payment> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            Join<Payment, MonthlyCollection> c = root.join("collection");
            Join<Payment, Member> m = root.join("member");
            ps.add(cb.equal(root.get("status"), PaymentStatus.PENDING));
            ps.add(cb.equal(c.get("bcGroup").get("status"), GroupStatus.ACTIVE));
            if (groupId != null) {
                ps.add(cb.equal(c.get("bcGroup").get("id"), groupId));
            }
            if (overdueOnly) {
                ps.add(cb.lessThan(c.<LocalDate>get("dueDate"), today));
            }
            addSearch(ps, cb, m, q);
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Pageable pageable = PageResponse.pageable(page, size, Sort.by("collection.dueDate", "member.seatNo"));
        Page<Payment> result = paymentRepository.findAll(spec, pageable);
        return PageResponse.of(result, p -> mapper.toResponse(p, today));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> history(Long memberId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ResourceNotFoundException("Member", memberId);
        }
        LocalDate today = LocalDate.now(clock);
        List<Payment> payments = paymentRepository.historyForMember(memberId);
        return payments.stream().map(p -> mapper.toResponse(p, today)).toList();
    }

    @Transactional
    public PaymentResponse update(Long id, UpdatePaymentRequest request) {
        Payment payment = paymentRepository.findDetailedById(id).orElseThrow(() -> new ResourceNotFoundException("Payment", id));
        MonthlyCollection collection = payment.getCollection();
        if (collection.getBcGroup().getStatus() != GroupStatus.ACTIVE) {
            throw new BusinessRuleException("This BC is not active, so its payments cannot be changed.");
        }
        if (collection.getStatus() == CollectionStatus.LOCKED) {
            throw new BusinessRuleException("This month is locked. A super admin can unlock it to make a correction.");
        }
        LocalDate today = LocalDate.now(clock);
        String before = describe(payment);
        if (request.status() == PaymentStatus.PAID) {
            LocalDate paidDate = request.paidDate() == null ? today : request.paidDate();
            if (paidDate.isAfter(today)) {
                throw new BadRequestException("The payment date cannot be in the future.");
            }
            Admin receiver = null;
            if (request.paidToAdminId() != null) {
                receiver = adminRepository.findById(request.paidToAdminId())
                        .filter(Admin::isEnabled)
                        .orElseThrow(() -> new BadRequestException("The admin chosen for 'paid to' was not found."));
            } else {
                // Nobody was chosen: the signed-in admin is the one who received the money.
                receiver = CurrentAdmin.find()
                        .flatMap(principal -> adminRepository.findById(principal.id()))
                        .filter(Admin::isEnabled)
                        .orElse(null);
            }
            payment.setStatus(PaymentStatus.PAID);
            payment.setAmountPaid(payment.getAmountDue());
            payment.setPaidDate(paidDate);
            payment.setPaidTo(receiver);
            payment.setReceiptNo("RC-" + paidDate.getYear() + "-" + String.format("%06d", payment.getId()));
        } else {
            // Marking a payment pending removes the date, the receiver and the receipt, so nothing stale is left behind.
            payment.setStatus(PaymentStatus.PENDING);
            payment.setAmountPaid(BigDecimal.ZERO);
            payment.setPaidDate(null);
            payment.setPaidTo(null);
            payment.setReceiptNo(null);
        }
        payment.setNotes(TextUtils.trimToNull(request.notes()));
        Payment saved = paymentRepository.save(payment);
        auditService.log("PAYMENT_UPDATED", "Payment", id,
                saved.getMember().getName() + " " + YearMonth.from(collection.getMonthStart()) + ": " + before + " -> " + describe(saved));
        return mapper.toResponse(saved, today);
    }

    @Transactional(readOnly = true)
    public Payment requirePaid(Long id) {
        Payment payment = paymentRepository.findDetailedById(id).orElseThrow(() -> new ResourceNotFoundException("Payment", id));
        if (payment.getStatus() != PaymentStatus.PAID) {
            throw new BusinessRuleException("A receipt can only be made for a payment that has been received.");
        }
        return payment;
    }

    private static void addSearch(List<Predicate> ps, jakarta.persistence.criteria.CriteriaBuilder cb,
                                  Join<Payment, Member> member, String q) {
        if (q == null || q.isBlank()) {
            return;
        }
        String text = q.trim();
        List<Predicate> any = new ArrayList<>();
        any.add(Spec.containsIgnoreCase(cb, member.get("name"), text));
        any.add(Spec.containsIgnoreCase(cb, member.get("phone"), text));
        if (text.matches("\\d{1,3}")) {
            any.add(cb.equal(member.get("seatNo"), Integer.parseInt(text)));
        }
        ps.add(cb.or(any.toArray(new Predicate[0])));
    }

    private static String describe(Payment p) {
        if (p.getStatus() == PaymentStatus.PAID) {
            return "PAID on " + p.getPaidDate() + (p.getPaidTo() == null ? "" : " to " + p.getPaidTo().getFullName());
        }
        return "PENDING";
    }
}
