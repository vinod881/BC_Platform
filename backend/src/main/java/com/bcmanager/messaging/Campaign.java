package com.bcmanager.messaging;

import com.bcmanager.common.persistence.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

/** A greeting or a broadcast that an admin scheduled for a later time. */
@Entity
@Table(name = "campaigns")
public class Campaign extends CreatedEntity {

    public enum Kind { GREETING, BROADCAST }

    public enum Audience { ALL, GROUP, MEMBERS }

    public enum State { SCHEDULED, PROCESSING, DONE, CANCELLED, FAILED }

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private Kind kind;

    private String occasion;
    private String title;
    private String subject;
    private String body;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private Audience audience;

    private Long groupId;
    private boolean whatsapp;
    private boolean email;
    private Instant scheduledAt;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "status")
    private State state;

    private int recipients;
    private String createdBy;
    private Instant processedAt;
    private String errorMessage;

    @jakarta.persistence.ElementCollection
    @jakarta.persistence.CollectionTable(name = "campaign_members", joinColumns = @jakarta.persistence.JoinColumn(name = "campaign_id"))
    @Column(name = "member_id")
    private java.util.Set<Long> memberIds = new java.util.HashSet<>();

    public Campaign() {
    }

    public java.util.Set<Long> getMemberIds() { return memberIds; }
    public void setMemberIds(java.util.Set<Long> memberIds) { this.memberIds = memberIds; }
    public Kind getKind() { return kind; }
    public void setKind(Kind kind) { this.kind = kind; }
    public String getOccasion() { return occasion; }
    public void setOccasion(String occasion) { this.occasion = occasion; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public Audience getAudience() { return audience; }
    public void setAudience(Audience audience) { this.audience = audience; }
    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }
    public boolean isWhatsapp() { return whatsapp; }
    public void setWhatsapp(boolean whatsapp) { this.whatsapp = whatsapp; }
    public boolean isEmail() { return email; }
    public void setEmail(boolean email) { this.email = email; }
    public Instant getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(Instant scheduledAt) { this.scheduledAt = scheduledAt; }
    public State getState() { return state; }
    public void setState(State state) { this.state = state; }
    public int getRecipients() { return recipients; }
    public void setRecipients(int recipients) { this.recipients = recipients; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Instant getProcessedAt() { return processedAt; }
    public void setProcessedAt(Instant processedAt) { this.processedAt = processedAt; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
