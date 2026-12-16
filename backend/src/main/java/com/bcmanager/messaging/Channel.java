package com.bcmanager.messaging;

/**
 * A way of reaching a person. A new channel (SMS, Telegram, mobile push) is added by listing it here and writing one
 * {@link ChannelSender} bean for it; the reminder, winner, campaign and report logic does not change.
 */
public enum Channel {
    WHATSAPP, EMAIL
}
