package com.bcmanager.payment.dto;

import com.bcmanager.collection.CollectionStatus;
import com.bcmanager.payment.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;

public record PaymentResponse(Long id, Long collectionId, YearMonth month, LocalDate dueDate,
                              CollectionStatus collectionStatus, Long groupId, String groupName, Long memberId,
                              int seatNo, String memberName, String memberPhone, BigDecimal amountDue,
                              BigDecimal amountPaid, PaymentStatus status, LocalDate paidDate, Long paidToAdminId,
                              String paidToName, String receiptNo, String notes, boolean late, boolean overdue,
                              Instant updatedAt, BigDecimal fineAmount) {
}
