package com.bcmanager.settings.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.Map;

public record UpdateSettingsRequest(@NotEmpty(message = "No settings were sent.") Map<String, String> values) {
}
