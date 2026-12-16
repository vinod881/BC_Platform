package com.bcmanager.messaging;

import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.member.Member;
import com.bcmanager.payment.Payment;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

/** Builds {@link Target}s (a person plus placeholder values) from members, months and payments. */
final class Targets {

    private Targets() {
    }

    static Map<String, String> base(String organization, Member m, MonthlyCollection c) {
        Map<String, String> v = new HashMap<>();
        v.put("Organization", organization);
        v.put("MemberName", m.getName());
        v.put("SeatNo", String.valueOf(m.getSeatNo()));
        v.put("BCName", m.getBcGroup().getName());
        if (c != null) {
            v.put("BCDate", Fmt.date(c.getBcDate()));
            v.put("DueDate", Fmt.date(c.getDueDate()));
            v.put("Month", Fmt.month(YearMonth.from(c.getMonthStart())));
        }
        return v;
    }

    static Target member(Member m, MonthlyCollection c, Map<String, String> values, String dedupeBase) {
        return new Target(m.getId(), m.getName(), m.getPhone(), m.getEmail(), m.getLanguage(), m.getBcGroup().getId(),
                m.getBcGroup().getName(), c == null ? null : c.getId(), null, values, dedupeBase, null, null);
    }

    /** Placeholder values for a payment reminder: Amount is the base amount, TotalDue includes any fine. */
    static Map<String, String> payment(String organization, Payment p) {
        Map<String, String> v = base(organization, p.getMember(), p.getCollection());
        v.put("Amount", Fmt.money(p.getAmountDue().subtract(p.getFineAmount())));
        v.put("FineAmount", Fmt.money(p.getFineAmount()));
        v.put("TotalDue", Fmt.money(p.getAmountDue()));
        return v;
    }
}
