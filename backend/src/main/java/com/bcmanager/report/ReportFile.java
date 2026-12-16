package com.bcmanager.report;

public record ReportFile(String filename, String contentType, byte[] content) {
}
