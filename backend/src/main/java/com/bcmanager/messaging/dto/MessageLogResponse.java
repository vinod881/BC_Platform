package com.bcmanager.messaging.dto;

import com.bcmanager.messaging.Channel;
import com.bcmanager.messaging.MessageStatus;
import com.bcmanager.messaging.MessageType;
import java.time.Instant;

public record MessageLogResponse(Long id, MessageType type, Channel channel, String provider, Long memberId,
                                 String memberName, String phone, String email, Long groupId, String groupName,
                                 String language, String subject, String message, MessageStatus status, int retries,
                                 int maxRetries, Instant sentAt, Instant createdAt, String error, String createdBy) {
}
