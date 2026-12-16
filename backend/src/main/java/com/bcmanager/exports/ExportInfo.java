package com.bcmanager.exports;

import java.time.Instant;
import java.time.YearMonth;

public record ExportInfo(Long collectionId, YearMonth month, String fileName, String path, long sizeBytes,
                         Instant generatedAt) {
}
