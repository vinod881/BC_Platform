package com.bcmanager.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Current password is required.") @Size(max = 100) String currentPassword,
        @NotBlank(message = "New password is required.") @Size(max = 100) String newPassword) {
}
