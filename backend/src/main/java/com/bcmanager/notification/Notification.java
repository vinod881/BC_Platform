package com.bcmanager.notification;

import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.common.persistence.CreatedEntity;
import com.bcmanager.group.BcGroup;
import com.bcmanager.member.Member;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "notifications")
public class Notification extends CreatedEntity {

    @Enumerated(EnumType.STRING)
    private NotificationKind kind;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id")
    private BcGroup bcGroup;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "collection_id")
    private MonthlyCollection collection;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    private LocalDate notificationDate;

    private String message;

    @Enumerated(EnumType.STRING)
    private NotificationStatus status;

    private Instant handledAt;

    private String handledBy;

    public Notification() {
    }

    public NotificationKind getKind() {
        return kind;
    }

    public void setKind(NotificationKind kind) {
        this.kind = kind;
    }

    public BcGroup getBcGroup() {
        return bcGroup;
    }

    public void setBcGroup(BcGroup bcGroup) {
        this.bcGroup = bcGroup;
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

    public LocalDate getNotificationDate() {
        return notificationDate;
    }

    public void setNotificationDate(LocalDate notificationDate) {
        this.notificationDate = notificationDate;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public void setStatus(NotificationStatus status) {
        this.status = status;
    }

    public Instant getHandledAt() {
        return handledAt;
    }

    public void setHandledAt(Instant handledAt) {
        this.handledAt = handledAt;
    }

    public String getHandledBy() {
        return handledBy;
    }

    public void setHandledBy(String handledBy) {
        this.handledBy = handledBy;
    }
}
