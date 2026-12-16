package com.bcmanager.admin.dto;

import com.bcmanager.admin.AdminRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateAdminRequest(
        @NotBlank(message = "Full name is required.") @Size(max = 80, message = "Full name is too long.") String fullName,
        @NotNull(message = "Role is required.") AdminRole role,
        boolean enabled) {
}
