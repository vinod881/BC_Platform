package com.bcmanager.admin.dto;

import com.bcmanager.admin.AdminRole;
import java.time.Instant;

public record AdminResponse(Long id, String username, String fullName, AdminRole role, boolean enabled,
                            boolean mustChangePassword, Instant lastLoginAt, Instant createdAt) {
}
