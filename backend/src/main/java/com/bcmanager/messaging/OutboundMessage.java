package com.bcmanager.messaging;

/** What a {@link ChannelSender} is asked to deliver. {@code to} is a phone number or an e-mail address. */
public record OutboundMessage(Channel channel, String to, String recipientName, String subject, String body,
                              MessageType type, String language) {
}
