package com.bcmanager.group.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.YearMonth;

public record GroupRequest(
        @NotBlank(message = "Name is required.") @Size(max = 80, message = "Name is too long.") String name,
        @NotNull(message = "Monthly amount is required.")
        @DecimalMin(value = "1", message = "Monthly amount must be at least 1.")
        @Digits(integer = 10, fraction = 2, message = "Monthly amount is not valid.") BigDecimal monthlyAmount,
        @NotNull(message = "Number of seats is required.")
        @Min(value = 1, message = "At least 1 seat.") @Max(value = 200, message = "At most 200 seats.") Integer seats,
        @NotNull(message = "Number of months is required.")
        @Min(value = 1, message = "At least 1 month.") @Max(value = 120, message = "At most 120 months.") Integer durationMonths,
        @NotNull(message = "First month is required.") YearMonth startMonth,
        @NotNull(message = "BC day is required.")
        @Min(value = 1, message = "BC day must be 1 to 28.") @Max(value = 28, message = "BC day must be 1 to 28.") Integer bcDay,
        @NotNull(message = "Last day to pay is required.")
        @Min(value = 1, message = "Last day to pay must be 1 to 28.") @Max(value = 28, message = "Last day to pay must be 1 to 28.") Integer dueDay,
        @Size(max = 500, message = "Notes are too long.") String notes) {
}
