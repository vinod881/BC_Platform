package com.bcmanager.notification;

import com.bcmanager.audit.AuditService;
import com.bcmanager.auth.AdminPrincipal;
import com.bcmanager.auth.CurrentAdmin;
import com.bcmanager.collection.CollectionRepository;
import com.bcmanager.collection.CollectionService;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.common.util.PhoneUtils;
import com.bcmanager.common.web.PageResponse;
import com.bcmanager.group.BcGroup;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.member.Member;
import com.bcmanager.member.MemberStatus;
import com.bcmanager.notification.dto.NotificationResponse;
import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentRepository;
import com.bcmanager.payment.PaymentStatus;
import com.bcmanager.settings.SettingService;
import jakarta.persistence.criteria.Predicate;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the reminder list. The system never sends messages itself: it prepares them, and an admin opens the
 * WhatsApp link and presses send, then marks the reminder as sent.
 */
@Service
public class NotificationService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final NotificationRepository notificationRepository;
    private final GroupRepository groupRepository;
    private final CollectionRepository collectionRepository;
    private final CollectionService collectionService;
    private final PaymentRepository paymentRepository;
    private final SettingService settingService;
    private final AuditService auditService;
    private final Clock clock;

    public NotificationService(NotificationRepository notificationRepository, GroupRepository groupRepository,
                               CollectionRepository collectionRepository, CollectionService collectionService,
                               PaymentRepository paymentRepository, SettingService settingService,
                               AuditService auditService, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.groupRepository = groupRepository;
        this.collectionRepository = collectionRepository;
        this.collectionService = collectionService;
        this.paymentRepository = paymentRepository;
        this.settingService = settingService;
        this.auditService = auditService;
        this.clock = clock;
    }

    /** Creates today's reminders. Safe to run many times: a reminder is never created twice for the same day. */
    @Transactional
    public int generate() {
        if (!settingService.getBoolean(SettingService.REMINDERS_ENABLED)) {
            return 0;
        }
        LocalDate today = LocalDate.now(clock);
        YearMonth current = YearMonth.from(today);
        for (BcGroup group : groupRepository.findByStatusOrderByNameAsc(GroupStatus.ACTIVE)) {
            collectionService.ensureCollectionsUpTo(group.getId(), YearMonth.from(today.plusDays(1)));
        }
        String org = settingService.getString(SettingService.ORGANIZATION_NAME);
        int created = 0;
        List<MonthlyCollection> collections = collectionRepository.findForActiveGroupsBetween(
                current.minusMonths(2).atDay(1), current.plusMonths(1).atDay(1));
        for (MonthlyCollection c : collections) {
            NotificationKind kind = kindFor(today, c);
            if (kind == null) {
                continue;
            }
            for (Payment p : paymentRepository.findForCollection(c.getId())) {
                Member m = p.getMember();
                if (p.getStatus() != PaymentStatus.PENDING || m.getStatus() != MemberStatus.ACTIVE) {
                    continue;
                }
                if (notificationRepository.existsByCollectionIdAndMemberIdAndKindAndNotificationDate(
                        c.getId(), m.getId(), kind, today)) {
                    continue;
                }
                Notification n = new Notification();
                n.setKind(kind);
                n.setBcGroup(c.getBcGroup());
                n.setCollection(c);
                n.setMember(m);
                n.setNotificationDate(today);
                n.setMessage(message(org, kind, c, m, p));
                n.setStatus(NotificationStatus.PENDING);
                notificationRepository.save(n);
                created++;
            }
        }
        if (created > 0) {
            auditService.log("REMINDERS_GENERATED", "Notification", null, created + " reminders created for " + today);
        }
        return created;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(NotificationStatus status, NotificationKind kind, Long groupId,
                                                   int page, int size) {
        Specification<Notification> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (status != null) {
                ps.add(cb.equal(root.get("status"), status));
            }
            if (kind != null) {
                ps.add(cb.equal(root.get("kind"), kind));
            }
            if (groupId != null) {
                ps.add(cb.equal(root.get("bcGroup").get("id"), groupId));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Pageable pageable = PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "notificationDate").and(Sort.by("id")));
        Page<Notification> result = notificationRepository.findAll(spec, pageable);
        return PageResponse.of(result, this::toResponse);
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return notificationRepository.countByStatus(NotificationStatus.PENDING);
    }

    @Transactional
    public NotificationResponse markSent(Long id) {
        return handle(id, NotificationStatus.SENT);
    }

    @Transactional
    public NotificationResponse dismiss(Long id) {
        return handle(id, NotificationStatus.DISMISSED);
    }

    private NotificationResponse handle(Long id, NotificationStatus target) {
        Notification n = notificationRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Reminder", id));
        n.setStatus(target);
        n.setHandledAt(Instant.now(clock));
        n.setHandledBy(CurrentAdmin.find().map(AdminPrincipal::username).orElse("system"));
        return toResponse(notificationRepository.save(n));
    }

    static NotificationKind kindFor(LocalDate today, MonthlyCollection c) {
        if (today.equals(c.getBcDate().minusDays(1))) {
            return NotificationKind.BEFORE_BC;
        }
        if (today.equals(c.getBcDate())) {
            return NotificationKind.ON_BC;
        }
        if (today.equals(c.getBcDate().plusDays(1))) {
            return NotificationKind.AFTER_BC;
        }
        if (today.isAfter(c.getDueDate())) {
            long days = ChronoUnit.DAYS.between(c.getDueDate(), today);
            if (days == 1 || days == 3 || days % 7 == 0) {
                return NotificationKind.OVERDUE;
            }
        }
        return null;
    }

    static String message(String org, NotificationKind kind, MonthlyCollection c, Member m, Payment p) {
        String month = YearMonth.from(c.getMonthStart()).getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH);
        String amount = "Rs " + p.getAmountDue().stripTrailingZeros().toPlainString();
        String group = c.getBcGroup().getName();
        String due = c.getDueDate().format(DAY);
        String head = "Hello " + m.getName() + ", this is a message from " + org + ". ";
        return switch (kind) {
            case BEFORE_BC -> head + "Tomorrow, " + c.getBcDate().format(DAY) + ", is the BC day for " + group + ". Your "
                    + month + " amount is " + amount + ". Please pay by " + due + ".";
            case ON_BC -> head + "Today is the BC day for " + group + ". Your " + month + " amount is " + amount
                    + ". Please pay by " + due + ".";
            case AFTER_BC -> head + "We have not yet received your " + month + " amount of " + amount + " for " + group
                    + ". Please pay by " + due + ".";
            case OVERDUE -> head + "Your " + month + " amount of " + amount + " for " + group + " was due on " + due
                    + " and is now overdue. Please pay as soon as possible.";
        };
    }

    private NotificationResponse toResponse(Notification n) {
        Member m = n.getMember();
        String url = null;
        if (PhoneUtils.isValid(m.getPhone())) {
            url = "https://wa.me/91" + m.getPhone() + "?text="
                    + URLEncoder.encode(n.getMessage(), StandardCharsets.UTF_8).replace("+", "%20");
        }
        return new NotificationResponse(n.getId(), n.getKind(), n.getBcGroup().getId(), n.getBcGroup().getName(),
                m.getId(), m.getSeatNo(), m.getName(), m.getPhone(), n.getNotificationDate(), n.getMessage(),
                n.getStatus(), url, n.getHandledAt(), n.getHandledBy());
    }
}
