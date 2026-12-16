package com.bcmanager.messaging;

/** Outcome of one delivery attempt. A failure that can never succeed (bad number) is marked not retryable. */
public record SendResult(boolean success, boolean retryable, String providerMessageId, String error) {

    public static SendResult ok(String providerMessageId) {
        return new SendResult(true, false, providerMessageId, null);
    }

    public static SendResult retry(String error) {
        return new SendResult(false, true, null, error);
    }

    public static SendResult permanent(String error) {
        return new SendResult(false, false, null, error);
    }
}
