package com.bcmanager.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PaymentFineTest {

    private static Payment payment(String due) {
        Payment p = new Payment();
        p.setAmountDue(new BigDecimal(due));
        return p;
    }

    @Test
    void fineIsAddedOnceOnTopOfTheAmountDue() {
        Payment p = payment("6500.00");
        assertThat(p.applyFine(new BigDecimal("1000.00"), Instant.now())).isTrue();
        assertThat(p.getAmountDue()).isEqualByComparingTo("7500");
        assertThat(p.getFineAmount()).isEqualByComparingTo("1000");
        assertThat(p.applyFine(new BigDecimal("1000.00"), Instant.now())).isFalse();
        assertThat(p.getAmountDue()).isEqualByComparingTo("7500");
    }

    @Test
    void waivingTheFineRestoresTheBaseAmount() {
        Payment p = payment("6500.00");
        p.applyFine(new BigDecimal("1000.00"), Instant.now());
        assertThat(p.waiveFine()).isTrue();
        assertThat(p.getAmountDue()).isEqualByComparingTo("6500");
        assertThat(p.waiveFine()).isFalse();
    }

    @Test
    void aZeroFineIsNotApplied() {
        Payment p = payment("6500.00");
        assertThat(p.applyFine(BigDecimal.ZERO, Instant.now())).isFalse();
        assertThat(p.getFineAppliedAt()).isNull();
    }
}
