package com.bcmanager.payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long>, JpaSpecificationExecutor<Payment> {

    @Override
    @EntityGraph(attributePaths = {"member", "collection", "collection.bcGroup", "paidTo"})
    Page<Payment> findAll(Specification<Payment> spec, Pageable pageable);

    @Query("select p from Payment p join fetch p.member join fetch p.collection c join fetch c.bcGroup "
            + "left join fetch p.paidTo where p.id = :id")
    Optional<Payment> findDetailedById(@Param("id") Long id);

    @Query("select p from Payment p join fetch p.member left join fetch p.paidTo "
            + "where p.collection.id = :collectionId order by p.member.seatNo asc")
    List<Payment> findForCollection(@Param("collectionId") Long collectionId);

    @Query("select p from Payment p join fetch p.collection c join fetch c.bcGroup left join fetch p.paidTo "
            + "where p.member.id = :memberId order by c.monthStart desc")
    List<Payment> historyForMember(@Param("memberId") Long memberId);

    @Query("select p from Payment p join fetch p.member m join fetch p.collection c "
            + "where c.bcGroup.id = :groupId and c.monthStart between :from and :to "
            + "order by c.monthStart asc, m.seatNo asc")
    List<Payment> findForGroupBetween(@Param("groupId") Long groupId, @Param("from") LocalDate from,
                                      @Param("to") LocalDate to);

    boolean existsByCollectionIdAndMemberId(Long collectionId, Long memberId);

    @Query("select count(p) from Payment p where p.member.id = :memberId and p.status = com.bcmanager.payment.PaymentStatus.PAID")
    long countPaidForMember(@Param("memberId") Long memberId);

    @Query("select count(p) from Payment p where p.member.id = :memberId "
            + "and p.collection.status = com.bcmanager.collection.CollectionStatus.LOCKED")
    long countInLockedMonths(@Param("memberId") Long memberId);

    @Query("select p from Payment p join fetch p.collection c where p.member.id = :memberId "
            + "and p.status = com.bcmanager.payment.PaymentStatus.PENDING "
            + "and c.status = com.bcmanager.collection.CollectionStatus.OPEN and c.monthStart >= :from")
    List<Payment> findPendingInOpenMonths(@Param("memberId") Long memberId, @Param("from") LocalDate from);

    @Modifying
    @Query("delete from Payment p where p.member.id = :memberId")
    int deleteAllForMember(@Param("memberId") Long memberId);

    /** Per month: [collectionId, count, sum(amountDue), sum(amountPaid)] for payments in the given status. */
    @Query("select p.collection.id, count(p), sum(p.amountDue), sum(p.amountPaid) from Payment p "
            + "where p.collection.bcGroup.id = :groupId and p.status = :status group by p.collection.id")
    List<Object[]> statsByGroup(@Param("groupId") Long groupId, @Param("status") PaymentStatus status);

    @Query("select sum(p.amountPaid) from Payment p where p.member.id = :memberId and p.collection.monthStart <= :month")
    BigDecimal sumPaidUpTo(@Param("memberId") Long memberId, @Param("month") LocalDate month);

    @Query("select sum(p.amountPaid) from Payment p where p.collection.id = :collectionId")
    BigDecimal sumPaidForCollection(@Param("collectionId") Long collectionId);

    @Query("select sum(p.amountPaid) from Payment p where p.collection.bcGroup.id = :groupId")
    BigDecimal sumPaidForGroup(@Param("groupId") Long groupId);

    @Query("select sum(p.amountDue) from Payment p where p.collection.bcGroup.id = :groupId "
            + "and p.status = com.bcmanager.payment.PaymentStatus.PENDING and p.collection.monthStart <= :upTo")
    BigDecimal sumPendingForGroupUpTo(@Param("groupId") Long groupId, @Param("upTo") LocalDate upTo);

    /** Unpaid payments past their due date that have not been fined yet (open months of active BCs, active members). */
    @Query("select p from Payment p join fetch p.member m join fetch p.collection c join fetch c.bcGroup g "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PENDING and p.fineAppliedAt is null and c.dueDate < :today "
            + "and c.status = com.bcmanager.collection.CollectionStatus.OPEN "
            + "and g.status = com.bcmanager.group.GroupStatus.ACTIVE and m.status = com.bcmanager.member.MemberStatus.ACTIVE")
    List<Payment> findFineCandidates(@Param("today") LocalDate today);

    /** Unpaid payments whose collection has the given due date (active BCs, active members). */
    @Query("select p from Payment p join fetch p.member m join fetch p.collection c join fetch c.bcGroup g "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PENDING and c.dueDate = :dueDate "
            + "and g.status = com.bcmanager.group.GroupStatus.ACTIVE and m.status = com.bcmanager.member.MemberStatus.ACTIVE")
    List<Payment> findPendingDueOn(@Param("dueDate") LocalDate dueDate);

    /** [status, sum(fineAmount)] for one month across active BCs. */
    @Query("select p.status, sum(p.fineAmount) from Payment p join p.collection c join c.bcGroup g "
            + "where g.status = com.bcmanager.group.GroupStatus.ACTIVE and c.monthStart = :month group by p.status")
    List<Object[]> fineTotalsForMonth(@Param("month") LocalDate month);

    /** Unpaid payments of one month across active BCs, for the monthly report. */
    @Query("select p from Payment p join fetch p.member m join fetch p.collection c join fetch c.bcGroup g "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PENDING and c.monthStart = :month "
            + "and g.status = com.bcmanager.group.GroupStatus.ACTIVE order by g.name, m.seatNo")
    List<Payment> findPendingForMonth(@Param("month") LocalDate month);

    /** [monthStart, status, count, sum(amountDue), sum(amountPaid)] across active BCs. */
    @Query("select c.monthStart, p.status, count(p), sum(p.amountDue), sum(p.amountPaid) from Payment p "
            + "join p.collection c join c.bcGroup g where g.status = com.bcmanager.group.GroupStatus.ACTIVE "
            + "and c.monthStart between :from and :to group by c.monthStart, p.status order by c.monthStart asc")
    List<Object[]> monthlyTotals(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [groupId, groupName, status, count, sum(amountDue), sum(amountPaid)] for one month across active BCs. */
    @Query("select g.id, g.name, p.status, count(p), sum(p.amountDue), sum(p.amountPaid) from Payment p "
            + "join p.collection c join c.bcGroup g where g.status = com.bcmanager.group.GroupStatus.ACTIVE "
            + "and c.monthStart = :month group by g.id, g.name, p.status order by g.name asc")
    List<Object[]> groupTotalsForMonth(@Param("month") LocalDate month);

    /** [adminId, sum(amountPaid), count] of paid payments for one month, by who received the money. */
    @Query("select a.id, sum(p.amountPaid), count(p) from Payment p join p.paidTo a join p.collection c "
            + "join c.bcGroup g where g.status = com.bcmanager.group.GroupStatus.ACTIVE "
            + "and p.status = com.bcmanager.payment.PaymentStatus.PAID and c.monthStart = :month group by a.id")
    List<Object[]> receivedByAdmin(@Param("month") LocalDate month);

    /** [adminId, sum(amountPaid), count] of every payment ever received, by who received the money. */
    @Query("select a.id, sum(p.amountPaid), count(p) from Payment p join p.paidTo a "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PAID group by a.id")
    List<Object[]> receivedByAdminAllTime();

    /** [count, sum(amountPaid)] of payments recorded with the given paid date across active BCs. */
    @Query("select count(p), sum(p.amountPaid) from Payment p join p.collection c join c.bcGroup g "
            + "where g.status = com.bcmanager.group.GroupStatus.ACTIVE "
            + "and p.status = com.bcmanager.payment.PaymentStatus.PAID and p.paidDate = :date")
    List<Object[]> paidOnDate(@Param("date") LocalDate date);

    /** [groupId, groupName, adminId, adminName, monthStart, count, sum(amountPaid)] of paid payments, for one BC. */
    @Query("select g.id, g.name, a.id, a.fullName, c.monthStart, count(p), sum(p.amountPaid) from Payment p "
            + "join p.paidTo a join p.collection c join c.bcGroup g "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PAID and g.id = :groupId "
            + "group by g.id, g.name, a.id, a.fullName, c.monthStart")
    List<Object[]> receiptsForGroup(@Param("groupId") Long groupId);

    /** Same rows for every active BC. */
    @Query("select g.id, g.name, a.id, a.fullName, c.monthStart, count(p), sum(p.amountPaid) from Payment p "
            + "join p.paidTo a join p.collection c join c.bcGroup g "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PAID "
            + "and g.status = com.bcmanager.group.GroupStatus.ACTIVE "
            + "group by g.id, g.name, a.id, a.fullName, c.monthStart")
    List<Object[]> receiptsForActiveGroups();

    /** [monthStart, count, sum(amountPaid)] of paid payments of one BC that have no receiver recorded. */
    @Query("select c.monthStart, count(p), sum(p.amountPaid) from Payment p join p.collection c "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PAID and p.paidTo is null and c.bcGroup.id = :groupId "
            + "group by c.monthStart")
    List<Object[]> unassignedForGroup(@Param("groupId") Long groupId);

    /** [count, sum(amountPaid)] of paid payments of active BCs that have no receiver recorded. */
    @Query("select count(p), sum(p.amountPaid) from Payment p join p.collection c join c.bcGroup g "
            + "where p.status = com.bcmanager.payment.PaymentStatus.PAID and p.paidTo is null "
            + "and g.status = com.bcmanager.group.GroupStatus.ACTIVE")
    List<Object[]> unassignedForActiveGroups();
}
