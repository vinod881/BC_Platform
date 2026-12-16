package com.bcmanager.messaging;

import com.bcmanager.payment.dto.PaymentResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Fines")
public class FineController {

    private final FineService fineService;

    public FineController(FineService fineService) {
        this.fineService = fineService;
    }

    /** Removes the late fine from an unpaid payment. */
    @DeleteMapping("/payments/{id}/fine")
    public PaymentResponse waive(@PathVariable Long id) {
        return fineService.waive(id);
    }
}
