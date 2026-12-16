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

/** Interakt public API (api.interakt.ai). */
@Component
public class InteraktWhatsAppSender extends HttpProviderSupport implements ChannelSender {

    private final MessagingProperties.Interakt config;

    public InteraktWhatsAppSender(MessagingProperties props, ObjectMapper mapper) {
        super(mapper);
        this.config = props.interakt();
    }

    @Override
    public Channel channel() {
        return Channel.WHATSAPP;
    }

    @Override
    public String providerId() {
        return "interakt";
    }

    @Override
    public boolean isConfigured() {
        return config.apiKey() != null && !config.apiKey().isBlank();
    }

    @Override
    public String configurationHint() {
        return "Set INTERAKT_API_KEY (the Base64 API key from Interakt developer settings).";
    }

    @Override
    public SendResult send(OutboundMessage message) {
        String digits = message.to().replaceAll("\\D", "");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("countryCode", config.countryCode());
        body.put("phoneNumber", digits.length() > 10 ? digits.substring(digits.length() - 10) : digits);
        body.put("type", "Text");
        body.put("data", Map.of("message", message.body()));
        try {
            return post("https://api.interakt.ai/v1/public/message/",
                    headers("Authorization", "Basic " + config.apiKey(), "Content-Type", "application/json"),
                    mapper.writeValueAsString(body), "/id");
        } catch (JsonProcessingException ex) {
            return SendResult.permanent("Could not build the request: " + ex.getOriginalMessage());
        }
    }
}
