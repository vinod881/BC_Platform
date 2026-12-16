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

/** Meta WhatsApp Cloud API (graph.facebook.com). */
@Component
public class MetaWhatsAppSender extends HttpProviderSupport implements ChannelSender {

    private final MessagingProperties.Meta config;

    public MetaWhatsAppSender(MessagingProperties props, ObjectMapper mapper) {
        super(mapper);
        this.config = props.meta();
    }

    @Override
    public Channel channel() {
        return Channel.WHATSAPP;
    }

    @Override
    public String providerId() {
        return "meta";
    }

    @Override
    public boolean isConfigured() {
        return notBlank(config.phoneNumberId()) && notBlank(config.accessToken());
    }

    @Override
    public String configurationHint() {
        return "Set META_WA_PHONE_NUMBER_ID and META_WA_ACCESS_TOKEN.";
    }

    @Override
    public SendResult send(OutboundMessage message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("messaging_product", "whatsapp");
        body.put("recipient_type", "individual");
        body.put("to", international(message.to()));
        body.put("type", "text");
        body.put("text", Map.of("preview_url", false, "body", message.body()));
        try {
            return post("https://graph.facebook.com/" + config.apiVersion() + "/" + config.phoneNumberId() + "/messages",
                    headers("Authorization", "Bearer " + config.accessToken(), "Content-Type", "application/json"),
                    mapper.writeValueAsString(body), "/messages/0/id");
        } catch (JsonProcessingException ex) {
            return SendResult.permanent("Could not build the request: " + ex.getOriginalMessage());
        }
    }

    private static boolean notBlank(String v) {
        return v != null && !v.isBlank();
    }
}
