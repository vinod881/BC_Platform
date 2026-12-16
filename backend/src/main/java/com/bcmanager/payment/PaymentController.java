package com.bcmanager.payment;

import com.bcmanager.common.web.PageResponse;
import com.bcmanager.payment.dto.PaymentResponse;
import com.bcmanager.payment.dto.UpdatePaymentRequest;
import com.bcmanager.report.ReceiptService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final ReceiptService receiptService;

    public PaymentController(PaymentService paymentService, ReceiptService receiptService) {
        this.paymentService = paymentService;
        this.receiptService = receiptService;
    }

    @GetMapping("/collections/{collectionId}/payments")
    public PageResponse<PaymentResponse> listForCollection(
            @PathVariable Long collectionId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(defaultValue = "false") boolean late,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return paymentService.listForCollection(collectionId, q, status, late, page, size);
    }

    @GetMapping("/payments/pending")
    public PageResponse<PaymentResponse> pending(
            @RequestParam(required = false) Long groupId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean overdueOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return paymentService.listPending(groupId, q, overdueOnly, page, size);
    }

    @PutMapping("/payments/{id}")
    public PaymentResponse update(@PathVariable Long id, @Valid @RequestBody UpdatePaymentRequest request) {
        return paymentService.update(id, request);
    }

    @GetMapping("/members/{memberId}/payments")
    public List<PaymentResponse> history(@PathVariable Long memberId) {
        return paymentService.history(memberId);
    }

    @GetMapping("/payments/{id}/receipt")
    public ResponseEntity<byte[]> receipt(@PathVariable Long id) {
        ReceiptService.Receipt receipt = receiptService.build(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(receipt.filename()).build().toString())
                .body(receipt.content());
    }
}
