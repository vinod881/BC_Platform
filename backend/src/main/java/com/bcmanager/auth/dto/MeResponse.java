package com.bcmanager.auth.dto;

import com.bcmanager.admin.AdminRole;

public record MeResponse(Long id, String username, String fullName, AdminRole role, boolean mustChangePassword) {
}
