package com.bcmanager.messaging;

public enum MessageStatus {
    /** Waiting to be sent (or waiting for the next retry). */
    QUEUED,
    /** Picked up by the dispatcher. */
    SENDING,
    /** Accepted by the provider. */
    SENT,
    /** Confirmed delivered by the provider (only when the provider reports it). */
    DELIVERED,
    /** Gave up: a permanent error, or every retry was used. */
    FAILED
}
