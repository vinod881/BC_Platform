package com.bcmanager.backup.dto;

import jakarta.validation.constraints.NotBlank;

public record RestoreRequest(@NotBlank String filename, @NotBlank String confirm) {
}
