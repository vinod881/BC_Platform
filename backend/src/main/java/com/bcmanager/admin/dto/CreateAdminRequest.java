package com.bcmanager.admin.dto;

import com.bcmanager.admin.AdminRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAdminRequest(
        @NotBlank(message = "Username is required.")
        @Pattern(regexp = "^[a-zA-Z0-9._-]{3,40}$", message = "Username must be 3 to 40 letters, digits, dots, dashes or underscores.")
        String username,
        @NotBlank(message = "Full name is required.") @Size(max = 80, message = "Full name is too long.") String fullName,
        @NotNull(message = "Role is required.") AdminRole role,
        @NotBlank(message = "A temporary password is required.") @Size(max = 100) String temporaryPassword) {
}
