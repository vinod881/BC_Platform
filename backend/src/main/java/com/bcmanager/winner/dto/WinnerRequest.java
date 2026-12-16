package com.bcmanager.winner.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The winner of a month. {@code amountPaid} is what the office really paid the winner (entered by the admin);
 * the office saving is worked out from it, so it is never assumed to be the full collection.
 */
public record WinnerRequest(
        @NotNull(message = "Choose a member.") Long memberId,
        @Size(max = 255, message = "Notes are too long.") String notes,
        @DecimalMin(value = "0.00", message = "The amount paid to the winner cannot be negative.")
        @Digits(integer = 12, fraction = 2, message = "The amount paid to the winner is not valid.") BigDecimal amountPaid,
        Long paidByAdminId,
        LocalDate paidOn) {

    public WinnerRequest(Long memberId, String notes) {
        this(memberId, notes, null, null, null);
    }
}
