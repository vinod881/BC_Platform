package com.bcmanager.messaging.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TemplateRequest(
        @NotBlank @Size(max = 40) String code,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{2,3}$", message = "Language must be a 2 or 3 letter code.") String language,
        @NotBlank(message = "Subject is required.") @Size(max = 200) String subject,
        @NotBlank(message = "Message is required.") @Size(max = 4000, message = "Message is too long.") String body) {
}
