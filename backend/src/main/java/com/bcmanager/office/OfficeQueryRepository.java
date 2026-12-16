package com.bcmanager.office;

import com.bcmanager.group.BcGroup;
import com.bcmanager.payment.Payment;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Read-only totals for the office account. The existing repositories are left as they are. */
public interface OfficeQueryRepository extends Repository<Payment, Long> {

    /**
     * Money really received, per BC month, split into the BC amount and the fine:
     * [collectionId, groupId, groupName, monthStart, bcDate, bcAmountReceived, fineReceived].
     */
    @Query("select c.id, g.id, g.name, c.monthStart, c.bcDate, sum(p.amountPaid - p.fineAmount), sum(p.fineAmount) "
            + "from Payment p join p.collection c join c.bcGroup g "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PAID "
            + "group by c.id, g.id, g.name, c.monthStart, c.bcDate")
    List<Object[]> receivedPerCollection();

    /** Money received by each admin per BC month (BC amount plus fines): [collectionId, adminId, adminName, total]. */
    @Query("select c.id, a.id, a.fullName, sum(p.amountPaid) from Payment p join p.collection c join p.paidTo a "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PAID group by c.id, a.id, a.fullName")
    List<Object[]> receivedPerCollectionAndAdmin();

    /** Fines still to be collected, per BC month: [collectionId, groupId, monthStart, fine]. */
    @Query("select c.id, g.id, c.monthStart, sum(p.fineAmount) from Payment p join p.collection c join c.bcGroup g "
            + "where p.status <> com.bcmanager.payment.PaymentStatus.PAID and p.fineAmount > 0 "
            + "group by c.id, g.id, c.monthStart")
    List<Object[]> finePendingPerCollection();

    /** Number of BC groups per status: [status, count]. */
    @Query("select g.status, count(g) from BcGroup g group by g.status")
    List<Object[]> groupCounts();

    /** Every winner: [winnerId, collectionId, groupId, groupName, monthStart, memberName, seatNo]. */
    @Query("select w.id, c.id, g.id, g.name, c.monthStart, m.name, m.seatNo "
            + "from Winner w join w.collection c join c.bcGroup g join w.member m")
    List<Object[]> winners();
}
