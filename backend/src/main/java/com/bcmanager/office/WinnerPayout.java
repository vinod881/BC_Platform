package com.bcmanager.office;

import com.bcmanager.common.persistence.AuditedEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** What the office actually paid a winner. The rest of the month's collection stays in the office. */
@Entity
@Table(name = "winner_payouts")
public class WinnerPayout extends AuditedEntity {

    private Long winnerId;
    private BigDecimal amountPaid;
    private LocalDate paidOn;
    private Long paidByAdminId;
    private String notes;

    public WinnerPayout() {
    }

    public Long getWinnerId() { return winnerId; }
    public void setWinnerId(Long winnerId) { this.winnerId = winnerId; }
    public BigDecimal getAmountPaid() { return amountPaid; }
    public void setAmountPaid(BigDecimal amountPaid) { this.amountPaid = amountPaid; }
    public LocalDate getPaidOn() { return paidOn; }
    public void setPaidOn(LocalDate paidOn) { this.paidOn = paidOn; }
    public Long getPaidByAdminId() { return paidByAdminId; }
    public void setPaidByAdminId(Long paidByAdminId) { this.paidByAdminId = paidByAdminId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
