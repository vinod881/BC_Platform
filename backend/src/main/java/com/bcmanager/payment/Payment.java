package com.bcmanager.payment;

import com.bcmanager.admin.Admin;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.common.persistence.AuditedEntity;
import com.bcmanager.member.Member;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "payments")
public class Payment extends AuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "collection_id")
    private MonthlyCollection collection;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    private BigDecimal amountDue;

    private BigDecimal amountPaid;

    /** The part of amountDue that is a late fine. amountDue always holds the full amount to pay. */
    private BigDecimal fineAmount = BigDecimal.ZERO;

    private Instant fineAppliedAt;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    private LocalDate paidDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "paid_to_admin_id")
    private Admin paidTo;

    private String receiptNo;

    private String notes;

    @Version
    private long version;

    public Payment() {
    }

    public MonthlyCollection getCollection() {
        return collection;
    }

    public void setCollection(MonthlyCollection collection) {
        this.collection = collection;
    }

    public Member getMember() {
        return member;
    }

    public void setMember(Member member) {
        this.member = member;
    }

    public BigDecimal getAmountDue() {
        return amountDue;
    }

    public void setAmountDue(BigDecimal amountDue) {
        this.amountDue = amountDue;
    }

    public BigDecimal getFineAmount() {
        return fineAmount;
    }

    public Instant getFineAppliedAt() {
        return fineAppliedAt;
    }

    /** Adds a fine on top of the base amount. Does nothing when a fine was already applied. */
    public boolean applyFine(BigDecimal fine, Instant when) {
        if (fineAppliedAt != null || fine.signum() <= 0) {
            return false;
        }
        this.fineAmount = fine;
        this.amountDue = this.amountDue.add(fine);
        this.fineAppliedAt = when;
        return true;
    }

    /** Removes the fine again, so the amount due goes back to the base amount. */
    public boolean waiveFine() {
        if (fineAmount.signum() == 0) {
            return false;
        }
        this.amountDue = this.amountDue.subtract(fineAmount);
        this.fineAmount = BigDecimal.ZERO;
        return true;
    }

    public BigDecimal getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(BigDecimal amountPaid) {
        this.amountPaid = amountPaid;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public LocalDate getPaidDate() {
        return paidDate;
    }

    public void setPaidDate(LocalDate paidDate) {
        this.paidDate = paidDate;
    }

    public Admin getPaidTo() {
        return paidTo;
    }

    public void setPaidTo(Admin paidTo) {
        this.paidTo = paidTo;
    }

    public String getReceiptNo() {
        return receiptNo;
    }

    public void setReceiptNo(String receiptNo) {
        this.receiptNo = receiptNo;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public long getVersion() {
        return version;
    }
}
