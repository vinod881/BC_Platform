package com.bcmanager.messaging.dto;

import com.bcmanager.messaging.MessageType;
import java.time.Instant;

/** One prepared WhatsApp message waiting for an admin to send it from their own WhatsApp. */
public record ManualWhatsAppItem(Long id, MessageType type, String memberName, String phone, String groupName,
                                 String message, Instant createdAt) {
}
