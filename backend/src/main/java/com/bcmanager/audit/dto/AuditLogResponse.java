package com.bcmanager.audit.dto;

import java.time.Instant;

public record AuditLogResponse(Long id, String adminUsername, String action, String entityType, String entityId,
                               String details, String ipAddress, Instant createdAt) {
}
