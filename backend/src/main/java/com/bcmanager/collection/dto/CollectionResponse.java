package com.bcmanager.collection.dto;

import com.bcmanager.collection.CollectionStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public record CollectionResponse(Long id, Long groupId, String groupName, YearMonth month, LocalDate bcDate,
                                 LocalDate dueDate, CollectionStatus status, long paidCount, long pendingCount,
                                 BigDecimal collectedAmount, BigDecimal pendingAmount, Long winnerMemberId,
                                 String winnerName, Integer winnerSeatNo) {
}
