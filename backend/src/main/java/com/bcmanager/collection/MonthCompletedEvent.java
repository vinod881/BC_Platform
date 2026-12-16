package com.bcmanager.collection;

/** Published when a month becomes read-only (locked). The Excel export of that month listens for it. */
public record MonthCompletedEvent(Long collectionId) {
}
