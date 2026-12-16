package com.bcmanager.messaging.provider;

import com.bcmanager.messaging.Channel;
import com.bcmanager.messaging.ChannelSender;
import com.bcmanager.messaging.MessagingProperties;
import com.bcmanager.messaging.OutboundMessage;
import com.bcmanager.messaging.SendResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Twilio WhatsApp (api.twilio.com Messages resource). */
@Component
public class TwilioWhatsAppSender extends HttpProviderSupport implements ChannelSender {

    private final MessagingProperties.Twilio config;

    public TwilioWhatsAppSender(MessagingProperties props, ObjectMapper mapper) {
        super(mapper);
        this.config = props.twilio();
    }

    @Override
    public Channel channel() {
        return Channel.WHATSAPP;
    }

    @Override
    public String providerId() {
        return "twilio";
    }

    @Override
    public boolean isConfigured() {
        return notBlank(config.accountSid()) && notBlank(config.authToken()) && notBlank(config.from());
    }

    @Override
    public String configurationHint() {
        return "Set TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN and TWILIO_WHATSAPP_FROM (for example +14155238886).";
    }

    @Override
    public SendResult send(OutboundMessage message) {
        String from = config.from().startsWith("whatsapp:") ? config.from() : "whatsapp:" + config.from();
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("From", from);
        fields.put("To", "whatsapp:+" + international(message.to()));
        fields.put("Body", message.body());
        String basic = Base64.getEncoder().encodeToString((config.accountSid() + ":" + config.authToken()).getBytes(StandardCharsets.UTF_8));
        return post("https://api.twilio.com/2010-04-01/Accounts/" + config.accountSid() + "/Messages.json",
                headers("Authorization", "Basic " + basic, "Content-Type", "application/x-www-form-urlencoded"),
                form(fields), "/sid");
    }

    private static boolean notBlank(String v) {
        return v != null && !v.isBlank();
    }
}
