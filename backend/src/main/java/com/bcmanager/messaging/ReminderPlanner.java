package com.bcmanager.messaging;

import com.bcmanager.collection.CollectionRepository;
import com.bcmanager.collection.CollectionService;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.group.BcGroup;
import com.bcmanager.group.GroupRepository;
import com.bcmanager.group.GroupStatus;
import com.bcmanager.member.Member;
import com.bcmanager.member.MemberRepository;
import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The daily plan. For one date it adds fines, then queues the BC reminder, the BC day reminder, the payment due
 * reminder and the final reminder, and on the last day of the month the monthly report. Every step uses the message
 * dedupe keys, so running the plan again (restart, catch-up) never sends anything twice.
 * The winner announcement is not part of this plan: it is queued the moment a winner is saved.
 */
@Service
public class ReminderPlanner {

    private static final Logger log = LoggerFactory.getLogger(ReminderPlanner.class);
    private static final Set<Channel> ALL = EnumSet.allOf(Channel.class);

    private final GroupRepository groups;
    private final CollectionRepository collections;
    private final CollectionService collectionService;
    private final MemberRepository members;
    private final PaymentRepository payments;
    private final MessageEnqueueService enqueue;
    private final FineService fines;
    private final MonthlyReportService reports;
    private final MessagingSettings settings;

    public ReminderPlanner(GroupRepository groups, CollectionRepository collections, CollectionService collectionService,
                           MemberRepository members, PaymentRepository payments, MessageEnqueueService enqueue,
                           FineService fines, MonthlyReportService reports, MessagingSettings settings) {
        this.groups = groups;
        this.collections = collections;
        this.collectionService = collectionService;
        this.members = members;
        this.payments = payments;
        this.enqueue = enqueue;
        this.fines = fines;
        this.reports = reports;
        this.settings = settings;
    }

    /** Runs every step for the date. A failing step is logged and does not stop the others. Returns a short summary. */
    public String runFor(LocalDate today) {
        List<String> summary = new ArrayList<>();
        step(summary, "fines", () -> fines.applyDueFines(today) + " applied");
        step(summary, "bc-reminder", () -> bcReminder(today).toString());
        step(summary, "bc-day", () -> bcDay(today).toString());
        step(summary, "due-reminder", () -> dueReminder(today).toString());
        step(summary, "final-reminder", () -> finalReminder(today).toString());
        if (today.equals(YearMonth.from(today).atEndOfMonth())) {
            step(summary, "monthly-report", () -> reports.sendFor(YearMonth.from(today)).toString());
        }
        return String.join(" | ", summary);
    }

    private void step(List<String> summary, String name, java.util.function.Supplier<String> work) {
        try {
            summary.add(name + ": " + work.get());
        } catch (RuntimeException ex) {
            log.error("Daily step '{}' failed.", name, ex);
            summary.add(name + ": FAILED " + ex.getClass().getSimpleName());
        }
    }

    /** The BC meeting is N days away (setting, default 1): message every active member of those BCs. */
    EnqueueResult bcReminder(LocalDate today) {
        int before = settings.bcDaysBefore();
        if (before <= 0) {
            return EnqueueResult.NONE; // "0 days before" is the BC day itself, which has its own message
        }
        return meeting(MessageType.BC_REMINDER, TemplateCodes.BC_REMINDER, today.plusDays(before), today);
    }

    EnqueueResult bcDay(LocalDate today) {
        return meeting(MessageType.BC_DAY, TemplateCodes.BC_DAY, today, today);
    }

    private EnqueueResult meeting(MessageType type, String code, LocalDate bcDate, LocalDate today) {
        for (BcGroup g : groups.findByStatusOrderByNameAsc(GroupStatus.ACTIVE)) {
            collectionService.ensureCollectionsUpTo(g.getId(), YearMonth.from(bcDate));
        }
        List<MonthlyCollection> due = collections.findByBcDateInActiveGroups(bcDate);
        if (due.isEmpty()) {
            return EnqueueResult.NONE;
        }
        Map<Long, MonthlyCollection> byGroup = due.stream().collect(Collectors.toMap(c -> c.getBcGroup().getId(), c -> c, (a, b) -> a));
        String org = settings.organization();
        List<Target> targets = new ArrayList<>();
        for (Member m : members.findActiveInGroups(byGroup.keySet())) {
            MonthlyCollection c = byGroup.get(m.getBcGroup().getId());
            targets.add(Targets.member(m, c, Targets.base(org, m, c), type + ":c" + c.getId() + ":m" + m.getId()));
        }
        return enqueue.enqueue(type, code, targets, ALL);
    }

    /** Unpaid payments whose due date is today (or N days ahead, setting): message only the people who still owe. */
    EnqueueResult dueReminder(LocalDate today) {
        LocalDate dueDate = today.plusDays(settings.dueDaysBefore());
        String org = settings.organization();
        List<Target> targets = new ArrayList<>();
        for (Payment p : payments.findPendingDueOn(dueDate)) {
            targets.add(Targets.member(p.getMember(), p.getCollection(), Targets.payment(org, p),
                    MessageType.DUE_REMINDER + ":c" + p.getCollection().getId() + ":m" + p.getMember().getId()));
        }
        return enqueue.enqueue(MessageType.DUE_REMINDER, TemplateCodes.DUE_REMINDER, targets, ALL);
    }

    /** Still unpaid N days after the due date (setting, default 1). Fines are added before this runs. */
    EnqueueResult finalReminder(LocalDate today) {
        LocalDate dueDate = today.minusDays(settings.finalDaysAfter());
        String org = settings.organization();
        List<Target> targets = new ArrayList<>();
        for (Payment p : payments.findPendingDueOn(dueDate)) {
            targets.add(Targets.member(p.getMember(), p.getCollection(), Targets.payment(org, p),
                    MessageType.FINAL_REMINDER + ":c" + p.getCollection().getId() + ":m" + p.getMember().getId()));
        }
        return enqueue.enqueue(MessageType.FINAL_REMINDER, TemplateCodes.FINAL_REMINDER, targets, ALL);
    }
}
