package com.bcmanager.messaging.provider;

import com.bcmanager.messaging.SendResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Shared HTTP plumbing for the WhatsApp providers: one client, timeouts, and the retry or permanent decision. */
abstract class HttpProviderSupport {

    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    protected final ObjectMapper mapper;

    protected HttpProviderSupport(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    /** Indian mobile number in international form without the plus sign: 9XXXXXXXXX becomes 919XXXXXXXXX. */
    protected static String international(String phone) {
        String digits = phone.replaceAll("\\D", "");
        return digits.length() > 10 ? digits : "91" + digits;
    }

    protected static String form(Map<String, String> fields) {
        return fields.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    protected static Map<String, String> headers(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    /**
     * Sends the request and turns the answer into a {@link SendResult}. {@code idPath} is a JSON pointer to the
     * provider's message id (blank when the provider answers with something else).
     */
    protected SendResult post(String url, Map<String, String> headers, String body, String idPath) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            headers.forEach(b::header);
            HttpResponse<String> response = CLIENT.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                return SendResult.ok(extractId(response.body(), idPath));
            }
            String error = "HTTP " + status + ": " + abbreviate(response.body());
            // 429 and server errors are worth another try; other 4xx mean the request itself is wrong.
            return status == 429 || status >= 500 ? SendResult.retry(error) : SendResult.permanent(error);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return SendResult.retry("Interrupted while sending.");
        } catch (IOException | RuntimeException ex) {
            return SendResult.retry("Could not reach the provider: " + abbreviate(ex.getMessage()));
        }
    }

    private String extractId(String body, String idPath) {
        if (idPath == null || idPath.isBlank() || body == null) {
            return null;
        }
        try {
            JsonNode node = mapper.readTree(body).at(idPath);
            return node.isMissingNode() || node.isNull() ? null : node.asText();
        } catch (IOException ex) {
            return null;
        }
    }

    protected static String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        String clean = text.replaceAll("\\s+", " ").trim();
        return clean.length() > 300 ? clean.substring(0, 300) + "..." : clean;
    }
}
