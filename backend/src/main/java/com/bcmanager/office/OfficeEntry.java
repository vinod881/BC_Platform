package com.bcmanager.office;

import com.bcmanager.common.persistence.AuditedEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** One manual line in the office account: a deposit, a withdrawal or an expense. */
@Entity
@Table(name = "office_entries")
public class OfficeEntry extends AuditedEntity {

    @Enumerated(EnumType.STRING)
    private EntryType entryType;
    private BigDecimal amount;
    private LocalDate entryDate;
    private Long handledByAdminId;
    private String notes;

    public OfficeEntry() {
    }

    public EntryType getEntryType() { return entryType; }
    public void setEntryType(EntryType entryType) { this.entryType = entryType; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public Long getHandledByAdminId() { return handledByAdminId; }
    public void setHandledByAdminId(Long handledByAdminId) { this.handledByAdminId = handledByAdminId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
