package com.bcmanager.report;

import com.bcmanager.payment.Payment;
import com.bcmanager.payment.PaymentService;
import com.bcmanager.settings.SettingService;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiptService {

    public record Receipt(String filename, byte[] content) {
    }

    private final PaymentService paymentService;
    private final SettingService settingService;

    public ReceiptService(PaymentService paymentService, SettingService settingService) {
        this.paymentService = paymentService;
        this.settingService = settingService;
    }

    @Transactional(readOnly = true)
    public Receipt build(Long paymentId) {
        Payment p = paymentService.requirePaid(paymentId);
        YearMonth month = YearMonth.from(p.getCollection().getMonthStart());
        String monthText = month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear();
        byte[] pdf = PdfRenderer.receipt(settingService.getString(SettingService.ORGANIZATION_NAME), p.getReceiptNo(),
                p.getCollection().getBcGroup().getName(), p.getMember().getName(), p.getMember().getSeatNo(), monthText,
                p.getAmountPaid(), p.getPaidDate(), p.getPaidTo() == null ? null : p.getPaidTo().getFullName());
        return new Receipt("Receipt-" + p.getReceiptNo() + ".pdf", pdf);
    }
}
