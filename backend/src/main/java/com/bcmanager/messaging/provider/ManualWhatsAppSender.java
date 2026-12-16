package com.bcmanager.messaging.provider;

import com.bcmanager.messaging.Channel;
import com.bcmanager.messaging.ChannelSender;
import com.bcmanager.messaging.OutboundMessage;
import com.bcmanager.messaging.SendResult;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * "Send from my own WhatsApp". The system prepares every WhatsApp message and keeps it in the "WhatsApp to send"
 * list; an admin opens each one in WhatsApp and presses Send. Nothing is sent by the server, so these messages are
 * parked far in the future and the dispatcher never touches them.
 */
@Component
public class ManualWhatsAppSender implements ChannelSender {

    public static final String PROVIDER_ID = "manual";
    /** A message waiting for an admin is parked here so the automatic sender ignores it. */
    public static final Instant PARKED = Instant.parse("2999-12-31T00:00:00Z");

    @Override
    public Channel channel() {
        return Channel.WHATSAPP;
    }

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public String configurationHint() {
        return "Nothing to set up. Open Messages, then WhatsApp to send, and send each message from your own WhatsApp.";
    }

    @Override
    public SendResult send(OutboundMessage message) {
        return new SendResult(false, false, null, "Manual WhatsApp: send this one from the WhatsApp to send list.");
    }
}
