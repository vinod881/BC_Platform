package com.bcmanager.dashboard.dto;

import com.bcmanager.audit.dto.AuditLogResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public record DashboardResponse(
        YearMonth month,
        long totalGroups,
        long activeMembers,
        BigDecimal monthlyCollection,
        BigDecimal pendingAmount,
        BigDecimal expectedAmount,
        BigDecimal fineCollected,
        BigDecimal finePending,
        long pendingMembers,
        ReceiverCard paidToAjay,
        ReceiverCard paidToAkash,
        long todaysPaymentsCount,
        BigDecimal todaysPaymentsAmount,
        List<UpcomingWinner> upcomingWinners,
        List<MonthPoint> monthlyTrend,
        List<GroupPoint> groupBreakdown,
        List<ReceiverPoint> receivedBy,
        List<AuditLogResponse> recentActivities) {

    public record UpcomingWinner(Long groupId, String groupName, Long collectionId, LocalDate bcDate, long daysLeft,
                                 boolean winnerSelected) {
    }

    public record MonthPoint(YearMonth month, BigDecimal collected, BigDecimal pending) {
    }

    /** One active BC with this month's numbers. monthNumber is 0 when the BC has not started yet. */
    public record GroupPoint(Long groupId, String groupName, BigDecimal monthlyAmount, int seats, int durationMonths,
                             int monthNumber, BigDecimal collected, BigDecimal pending, long paidCount,
                             long pendingCount) {
    }

    public record ReceiverPoint(Long adminId, String name, BigDecimal amount, long count) {
    }

    /**
     * Money received by one named collector (Ajay or Akash). {@code configured} is false when no admin with that name
     * exists yet, so the screen can say so instead of silently showing zero.
     */
    public record ReceiverCard(boolean configured, Long adminId, String name, BigDecimal monthAmount, long monthCount,
                               BigDecimal totalAmount) {
    }
}
