package com.bcmanager.messaging;

import com.bcmanager.settings.SettingService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * Wraps a plain message body in the HTML e-mail layout (templates/email/layout.html). Everything from the message is
 * HTML-escaped. Lines starting with "## " become headings and lines starting with "- " become list items, so reports
 * read well in both the plain text and the HTML part.
 */
@Component
public class EmailTemplateRenderer {

    private final String layout;
    private final SettingService settings;

    public EmailTemplateRenderer(SettingService settings) {
        this.settings = settings;
        try (var in = new ClassPathResource("templates/email/layout.html").getInputStream()) {
            this.layout = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException("The e-mail layout could not be loaded.", ex);
        }
    }

    public String render(String title, String body) {
        String organization = HtmlUtils.htmlEscape(settings.getString(SettingService.ORGANIZATION_NAME));
        return layout.replace("{{title}}", HtmlUtils.htmlEscape(title == null ? "" : title))
                .replace("{{organization}}", organization)
                .replace("{{content}}", content(body == null ? "" : body));
    }

    static String content(String body) {
        StringBuilder out = new StringBuilder();
        boolean inList = false;
        for (String raw : body.replace("\r", "").split("\n", -1)) {
            String line = raw.strip();
            boolean bullet = line.startsWith("- ");
            if (inList && !bullet) {
                out.append("</ul>");
                inList = false;
            }
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("## ")) {
                out.append("<h2 style=\"margin:20px 0 8px 0;font-size:16px;color:#1565c0;\">")
                        .append(HtmlUtils.htmlEscape(line.substring(3))).append("</h2>");
            } else if (bullet) {
                if (!inList) {
                    out.append("<ul style=\"margin:0 0 12px 0;padding-left:20px;\">");
                    inList = true;
                }
                out.append("<li style=\"margin:2px 0;\">").append(HtmlUtils.htmlEscape(line.substring(2))).append("</li>");
            } else {
                out.append("<p style=\"margin:0 0 10px 0;\">").append(HtmlUtils.htmlEscape(line)).append("</p>");
            }
        }
        if (inList) {
            out.append("</ul>");
        }
        return out.toString();
    }
}
