package com.bcmanager.messaging.dto;

import java.time.Instant;

public record TemplateResponse(Long id, String code, String description, String language, String subject, String body,
                               String updatedBy, Instant updatedAt) {
}
