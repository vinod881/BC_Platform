package com.bcmanager.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProviderErrorTest {

    @Test
    void sendResultKinds() {
        assertThat(SendResult.ok("id").success()).isTrue();
        assertThat(SendResult.retry("x").retryable()).isTrue();
        assertThat(SendResult.permanent("x").retryable()).isFalse();
        assertThat(SendResult.permanent("x").success()).isFalse();
    }

    @Test
    void enqueueResultsAdd() {
        EnqueueResult sum = new EnqueueResult(2, 1, 3, 0).plus(new EnqueueResult(1, 0, 0, 4));
        assertThat(sum).isEqualTo(new EnqueueResult(3, 1, 3, 4));
    }
}
