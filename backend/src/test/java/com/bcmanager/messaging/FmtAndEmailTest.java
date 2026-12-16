package com.bcmanager.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

class FmtAndEmailTest {

    @Test
    void moneyDropsEmptyDecimals() {
        assertThat(Fmt.money(new BigDecimal("7500.00"))).isEqualTo("7500");
        assertThat(Fmt.money(new BigDecimal("7500.50"))).isEqualTo("7500.50");
        assertThat(Fmt.money(null)).isEqualTo("0");
    }

    @Test
    void datesAndMonthsAreReadable() {
        assertThat(Fmt.date(LocalDate.of(2026, 12, 5))).isEqualTo("5 Dec 2026");
        assertThat(Fmt.month(YearMonth.of(2026, 12))).isEqualTo("December 2026");
    }

    @Test
    void emailContentIsEscapedAndStructured() {
        String html = EmailTemplateRenderer.content("## Summary\n- Total: 5\n\n<script>alert(1)</script>");
        assertThat(html).contains("<h2").contains("<li").contains("&lt;script&gt;").doesNotContain("<script>");
    }
}
