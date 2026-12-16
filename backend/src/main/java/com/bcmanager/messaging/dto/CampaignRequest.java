package com.bcmanager.messaging.dto;

import com.bcmanager.messaging.Campaign;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

/**
 * {@code scheduledAt} is a local date and time in the notification time zone; empty means send now. For a greeting an
 * empty {@code body} uses the stored template of the occasion (in each member's language).
 */
public record CampaignRequest(
        @NotNull Campaign.Kind kind,
        @NotBlank @Size(max = 20) String occasion,
        @NotBlank(message = "Title is required.") @Size(max = 120) String title,
        @Size(max = 200) String subject,
        @Size(max = 4000, message = "Message is too long.") String body,
        @NotNull Campaign.Audience audience,
        Long groupId,
        @Size(max = 1000, message = "Choose at most 1000 members.") List<Long> memberIds,
        boolean whatsapp,
        boolean email,
        LocalDateTime scheduledAt) {
}
