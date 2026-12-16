package com.bcmanager.messaging;

import com.bcmanager.member.Member;
import com.bcmanager.member.MemberRepository;
import com.bcmanager.winner.Winner;
import com.bcmanager.winner.WinnerRepository;
import com.bcmanager.winner.WinnerSelectedEvent;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Announces the winner to every active member of the BC as soon as the admin saves the winner. There is no date rule and
 * no extra button. A failure here never undoes the winner: it is logged, and the admin can see it in the history.
 */
@Component
public class WinnerAnnouncementListener {

    private static final Logger log = LoggerFactory.getLogger(WinnerAnnouncementListener.class);

    private final WinnerRepository winners;
    private final MemberRepository members;
    private final MessageEnqueueService enqueue;
    private final MessagingSettings settings;

    public WinnerAnnouncementListener(WinnerRepository winners, MemberRepository members, MessageEnqueueService enqueue,
                                      MessagingSettings settings) {
        this.winners = winners;
        this.members = members;
        this.enqueue = enqueue;
        this.settings = settings;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onWinnerSelected(WinnerSelectedEvent event) {
        try {
            Winner w = winners.findWithDetails(event.winnerId()).orElse(null);
            if (w == null) {
                return;
            }
            String org = settings.organization();
            List<Target> targets = new ArrayList<>();
            for (Member m : members.findActiveInGroups(List.of(w.getBcGroup().getId()))) {
                Map<String, String> values = Targets.base(org, m, w.getCollection());
                values.put("WinnerName", w.getMember().getName());
                values.put("SeatNo", String.valueOf(w.getMember().getSeatNo()));
                targets.add(Targets.member(m, w.getCollection(), values, "WINNER:w" + w.getId() + ":m" + m.getId()));
            }
            enqueue.enqueue(MessageType.WINNER, TemplateCodes.WINNER, targets, EnumSet.allOf(Channel.class));
        } catch (RuntimeException ex) {
            log.error("The winner announcement for winner {} could not be queued.", event.winnerId(), ex);
        }
    }
}
