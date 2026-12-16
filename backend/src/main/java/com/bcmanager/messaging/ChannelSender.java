package com.bcmanager.messaging;

/**
 * One way of delivering messages on one channel through one provider. Every implementation is a Spring bean and is
 * found automatically, so a new provider is a new class and nothing else.
 */
public interface ChannelSender {

    Channel channel();

    /** Short lower case id, e.g. "meta" or "smtp". The WhatsApp provider is chosen by this id in the settings. */
    String providerId();

    /** True when every credential this provider needs is present in the environment. */
    boolean isConfigured();

    /** Tells the admin which environment variables are missing. */
    String configurationHint();

    /** Must not throw: every failure is reported in the result. */
    SendResult send(OutboundMessage message);
}
