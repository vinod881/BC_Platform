package com.bcmanager.messaging.dto;

public record MessagingStats(long total, long sent, long delivered, long failed, long pending, long retries, long scheduled) {
}
