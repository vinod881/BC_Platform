package com.bcmanager.messaging.dto;

import com.bcmanager.messaging.Channel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TestMessageRequest(@NotNull Channel channel, @NotBlank @Size(max = 160) String to) {
}
