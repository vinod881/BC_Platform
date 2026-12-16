package com.bcmanager.group.dto;

import java.math.BigDecimal;

public record GroupSummary(Long groupId, String name, BigDecimal totalCollected, BigDecimal pendingToDate,
                           int monthsGenerated, int monthsTotal, long winnersCount, long activeMembers, int seats) {
}
