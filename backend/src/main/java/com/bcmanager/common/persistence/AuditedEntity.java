package com.bcmanager.common.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;

/** Base for records that change over time: adds a last-changed time. */
@MappedSuperclass
public abstract class AuditedEntity extends CreatedEntity {

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void stampUpdatedOnCreate() {
        updatedAt = Instant.now();
    }

    @PreUpdate
    void stampUpdated() {
        updatedAt = Instant.now();
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
