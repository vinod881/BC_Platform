package com.bcmanager.receipts;

import com.bcmanager.receipts.ReceiptDtos.DashboardReceipts;
import com.bcmanager.receipts.ReceiptDtos.GroupReceipts;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Money received by")
public class ReceiptsController {

    private final ReceiptsService service;

    public ReceiptsController(ReceiptsService service) {
        this.service = service;
    }

    /** For one BC page: how many members paid Ajay and Akash, and how much, for every month. */
    @GetMapping("/groups/{groupId}/receipts")
    public GroupReceipts forGroup(@PathVariable Long groupId) {
        return service.forGroup(groupId);
    }

    /** For the dashboard: each receiver, this month and all time, split by BC. */
    @GetMapping("/dashboard/receipts")
    public DashboardReceipts forDashboard() {
        return service.forDashboard();
    }
}
