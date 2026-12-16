package com.bcmanager.backup.dto;

import java.time.Instant;

public record BackupInfo(String filename, long sizeBytes, Instant createdAt, String kind) {
}
