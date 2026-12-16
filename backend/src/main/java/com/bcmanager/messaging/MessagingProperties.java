package com.bcmanager.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Provider credentials. They come from the environment and are never stored in the database or sent to the browser. */
@ConfigurationProperties(prefix = "app.messaging")
public record MessagingProperties(
        @DefaultValue Meta meta,
        @DefaultValue Twilio twilio,
        @DefaultValue Interakt interakt,
        @DefaultValue Gupshup gupshup,
        @DefaultValue Email email,
        @DefaultValue("8") int workers,
        @DefaultValue("50") int batchSize) {

    public record Meta(String phoneNumberId, String accessToken, @DefaultValue("v21.0") String apiVersion) {
    }

    public record Twilio(String accountSid, String authToken, String from) {
    }

    public record Interakt(String apiKey, @DefaultValue("+91") String countryCode) {
    }

    public record Gupshup(String apiKey, String source, String appName) {
    }

    public record Email(String from, @DefaultValue("BC Office") String fromName) {
    }

    static boolean has(String value) {
        return value != null && !value.isBlank();
    }
}
