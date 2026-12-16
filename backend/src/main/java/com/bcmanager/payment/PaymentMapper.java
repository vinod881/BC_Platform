package com.bcmanager.payment;

import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.member.Member;
import com.bcmanager.payment.dto.PaymentResponse;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {

    public PaymentResponse toResponse(Payment p, LocalDate today) {
        MonthlyCollection c = p.getCollection();
        Member m = p.getMember();
        boolean paid = p.getStatus() == PaymentStatus.PAID;
        boolean late = paid && p.getPaidDate() != null && p.getPaidDate().isAfter(c.getDueDate());
        boolean overdue = !paid && today.isAfter(c.getDueDate());
        return new PaymentResponse(p.getId(), c.getId(), YearMonth.from(c.getMonthStart()), c.getDueDate(),
                c.getStatus(), c.getBcGroup().getId(), c.getBcGroup().getName(), m.getId(), m.getSeatNo(), m.getName(),
                m.getPhone(), p.getAmountDue(), p.getAmountPaid(), p.getStatus(), p.getPaidDate(),
                p.getPaidTo() == null ? null : p.getPaidTo().getId(),
                p.getPaidTo() == null ? null : p.getPaidTo().getFullName(), p.getReceiptNo(), p.getNotes(), late,
                overdue, p.getUpdatedAt(), p.getFineAmount());
    }
}
