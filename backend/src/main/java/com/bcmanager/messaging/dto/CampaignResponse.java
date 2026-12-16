package com.bcmanager.messaging.dto;

import com.bcmanager.messaging.Campaign;
import java.time.Instant;
import java.time.LocalDateTime;

public record CampaignResponse(Long id, Campaign.Kind kind, String occasion, String title, String subject, String body,
                               Campaign.Audience audience, Long groupId, String groupName, int selectedMembers,
                               boolean whatsapp, boolean email, LocalDateTime scheduledAt, Campaign.State state,
                               int recipients, String createdBy, Instant processedAt, String errorMessage) {
}
