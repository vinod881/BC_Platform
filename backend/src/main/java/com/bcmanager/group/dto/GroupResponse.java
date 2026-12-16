package com.bcmanager.group.dto;

import com.bcmanager.group.GroupStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;

public record GroupResponse(Long id, String name, BigDecimal monthlyAmount, int seats, int durationMonths,
                            YearMonth startMonth, YearMonth endMonth, int bcDay, int dueDay, GroupStatus status,
                            String notes, long memberCount, Instant createdAt, Instant closedAt) {
}
