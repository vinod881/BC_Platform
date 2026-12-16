package com.bcmanager.collection;

import com.bcmanager.common.persistence.AuditedEntity;
import com.bcmanager.group.BcGroup;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "monthly_collections")
public class MonthlyCollection extends AuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id")
    private BcGroup bcGroup;

    private LocalDate monthStart;

    private LocalDate bcDate;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    private CollectionStatus status;

    private Instant lockedAt;

    private boolean manuallyUnlocked;

    public MonthlyCollection() {
    }

    public BcGroup getBcGroup() {
        return bcGroup;
    }

    public void setBcGroup(BcGroup bcGroup) {
        this.bcGroup = bcGroup;
    }

    public LocalDate getMonthStart() {
        return monthStart;
    }

    public void setMonthStart(LocalDate monthStart) {
        this.monthStart = monthStart;
    }

    public LocalDate getBcDate() {
        return bcDate;
    }

    public void setBcDate(LocalDate bcDate) {
        this.bcDate = bcDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public CollectionStatus getStatus() {
        return status;
    }

    public void setStatus(CollectionStatus status) {
        this.status = status;
    }

    public Instant getLockedAt() {
        return lockedAt;
    }

    public void setLockedAt(Instant lockedAt) {
        this.lockedAt = lockedAt;
    }

    public boolean isManuallyUnlocked() {
        return manuallyUnlocked;
    }

    public void setManuallyUnlocked(boolean manuallyUnlocked) {
        this.manuallyUnlocked = manuallyUnlocked;
    }
}
