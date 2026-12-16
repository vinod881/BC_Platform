package com.bcmanager.receipts;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Who received the money, per BC and per month. */
public final class ReceiptDtos {

    private ReceiptDtos() {
    }

    /** What one receiver took in: how many members paid them and how much. */
    public record ReceiverAmount(Long adminId, String name, long count, BigDecimal amount) {
    }

    /** One month of a BC. */
    public record MonthReceipts(Long collectionId, LocalDate month, String status, List<ReceiverAmount> receivers,
                                long unassignedCount, BigDecimal unassignedAmount) {
    }

    /** Every month of one BC, plus the totals of all months together. */
    public record GroupReceipts(Long groupId, String groupName, List<ReceiverAmount> totals,
                                List<MonthReceipts> months) {
    }

    /** One BC inside a receiver's dashboard block. */
    public record BcReceipt(Long groupId, String groupName, long monthCount, BigDecimal monthAmount,
                            long totalCount, BigDecimal totalAmount) {
    }

    /** One receiver on the dashboard: this month and all time, split by BC. */
    public record ReceiverBlock(Long adminId, String name, long monthCount, BigDecimal monthAmount,
                                long totalCount, BigDecimal totalAmount, List<BcReceipt> groups) {
    }

    public record DashboardReceipts(LocalDate month, List<ReceiverBlock> receivers,
                                    long unassignedCount, BigDecimal unassignedAmount) {
    }
}
