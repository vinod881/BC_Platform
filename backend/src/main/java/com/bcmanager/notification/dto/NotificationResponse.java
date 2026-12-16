package com.bcmanager.notification.dto;

import com.bcmanager.notification.NotificationKind;
import com.bcmanager.notification.NotificationStatus;
import java.time.Instant;
import java.time.LocalDate;

public record NotificationResponse(Long id, NotificationKind kind, Long groupId, String groupName, Long memberId,
                                   int seatNo, String memberName, String memberPhone, LocalDate notificationDate,
                                   String message, NotificationStatus status, String whatsappUrl, Instant handledAt,
                                   String handledBy) {
}
