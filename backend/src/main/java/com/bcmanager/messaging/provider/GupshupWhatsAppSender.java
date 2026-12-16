package com.bcmanager.messaging.provider;

import com.bcmanager.messaging.Channel;
import com.bcmanager.messaging.ChannelSender;
import com.bcmanager.messaging.MessagingProperties;
import com.bcmanager.messaging.OutboundMessage;
import com.bcmanager.messaging.SendResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Gupshup WhatsApp (api.gupshup.io session message endpoint). */
@Component
public class GupshupWhatsAppSender extends HttpProviderSupport implements ChannelSender {

    private final MessagingProperties.Gupshup config;

    public GupshupWhatsAppSender(MessagingProperties props, ObjectMapper mapper) {
        super(mapper);
        this.config = props.gupshup();
    }

    @Override
    public Channel channel() {
        return Channel.WHATSAPP;
    }

    @Override
    public String providerId() {
        return "gupshup";
    }

    @Override
    public boolean isConfigured() {
        return notBlank(config.apiKey()) && notBlank(config.source());
    }

    @Override
    public String configurationHint() {
        return "Set GUPSHUP_API_KEY, GUPSHUP_SOURCE (your WhatsApp number) and GUPSHUP_APP_NAME.";
    }

    @Override
    public SendResult send(OutboundMessage message) {
        try {
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("channel", "whatsapp");
            fields.put("source", config.source());
            fields.put("destination", international(message.to()));
            fields.put("message", mapper.writeValueAsString(Map.of("type", "text", "text", message.body())));
            if (notBlank(config.appName())) {
                fields.put("src.name", config.appName());
            }
            return post("https://api.gupshup.io/sm/api/v1/msg",
                    headers("apikey", config.apiKey(), "Content-Type", "application/x-www-form-urlencoded"),
                    form(fields), "/messageId");
        } catch (JsonProcessingException ex) {
            return SendResult.permanent("Could not build the request: " + ex.getOriginalMessage());
        }
    }

    private static boolean notBlank(String v) {
        return v != null && !v.isBlank();
    }
}
