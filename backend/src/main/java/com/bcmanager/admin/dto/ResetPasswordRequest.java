package com.bcmanager.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "A temporary password is required.") @Size(max = 100) String temporaryPassword) {
}
