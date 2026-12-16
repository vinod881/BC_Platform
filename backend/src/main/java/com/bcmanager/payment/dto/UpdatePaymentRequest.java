package com.bcmanager.payment.dto;

import com.bcmanager.payment.PaymentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record UpdatePaymentRequest(
        @NotNull(message = "Status is required.") PaymentStatus status,
        LocalDate paidDate,
        Long paidToAdminId,
        @Size(max = 255, message = "Notes are too long.") String notes) {
}
