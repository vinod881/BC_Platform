package com.bcmanager.office;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class OfficeDtos {

    private OfficeDtos() {
    }

    public record AdminMoney(Long adminId, String adminName, BigDecimal received, BigDecimal paidOut, BigDecimal holding) {
    }

    public record Collected(BigDecimal collected, BigDecimal fines) {
    }

    public record Summary(
            int totalGroups,
            int activeGroups,
            int completedGroups,
            BigDecimal totalCollected,
            BigDecimal totalPaidToWinners,
            BigDecimal totalFines,
            BigDecimal finePending,
            BigDecimal officeSaving,
            BigDecimal deposits,
            BigDecimal withdrawals,
            BigDecimal expenses,
            BigDecimal officeBalance,
            int pendingPayouts,
            List<AdminMoney> byAdmin) {
    }

    public record WinnerRow(
            Long winnerId,
            Long collectionId,
            Long groupId,
            String groupName,
            LocalDate monthStart,
            String memberName,
            int seatNo,
            BigDecimal collected,
            BigDecimal fines,
            BigDecimal amountPaid,
            BigDecimal saving,
            LocalDate paidOn,
            Long paidByAdminId,
            String paidByName,
            String notes) {
    }

    public record PayoutRequest(
            @NotNull @DecimalMin("0.00") BigDecimal amountPaid,
            @NotNull LocalDate paidOn,
            Long paidByAdminId,
            @Size(max = 255) String notes) {
    }

    public record EntryRequest(
            @NotNull EntryType entryType,
            @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
            @NotNull LocalDate entryDate,
            Long handledByAdminId,
            @NotBlank @Size(max = 255) String notes) {
    }

    public record EntryView(
            Long id, EntryType entryType, BigDecimal amount, LocalDate entryDate,
            Long handledByAdminId, String handledByName, String notes, Instant createdAt) {
    }
}
