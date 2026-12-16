package com.bcmanager.winner.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;

public record WinnerResponse(Long id, Long groupId, Long collectionId, YearMonth month, Long memberId, int seatNo,
                             String memberName, String memberPhone, BigDecimal payoutAmount,
                             BigDecimal totalPaidByMember, String selectedBy, String notes, Instant selectedAt) {
}
