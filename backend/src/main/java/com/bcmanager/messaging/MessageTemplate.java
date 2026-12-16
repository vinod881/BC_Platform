package com.bcmanager.messaging;

import com.bcmanager.common.persistence.CreatedEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

/** An editable message text for one template code in one language. */
@Entity
@Table(name = "message_templates")
public class MessageTemplate extends CreatedEntity {

    private String code;
    private String language;
    private String subject;
    private String body;
    private String updatedBy;
    private Instant updatedAt;

    public MessageTemplate() {
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
