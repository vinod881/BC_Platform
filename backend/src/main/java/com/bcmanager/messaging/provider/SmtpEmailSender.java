package com.bcmanager.messaging.provider;

import com.bcmanager.messaging.Channel;
import com.bcmanager.messaging.ChannelSender;
import com.bcmanager.messaging.EmailTemplateRenderer;
import com.bcmanager.messaging.MessagingProperties;
import com.bcmanager.messaging.OutboundMessage;
import com.bcmanager.messaging.SendResult;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/** E-mail over SMTP. Configured with the standard spring.mail.* properties. Sends a plain text and an HTML part. */
@Component
public class SmtpEmailSender implements ChannelSender {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final MessagingProperties.Email config;
    private final EmailTemplateRenderer renderer;

    public SmtpEmailSender(ObjectProvider<JavaMailSender> mailSender, MessagingProperties props, EmailTemplateRenderer renderer) {
        this.mailSender = mailSender;
        this.config = props.email();
        this.renderer = renderer;
    }

    @Override
    public Channel channel() {
        return Channel.EMAIL;
    }

    @Override
    public String providerId() {
        return "smtp";
    }

    @Override
    public boolean isConfigured() {
        JavaMailSender sender = mailSender.getIfAvailable();
        boolean hasHost = sender instanceof org.springframework.mail.javamail.JavaMailSenderImpl impl
                && impl.getHost() != null && !impl.getHost().isBlank();
        return hasHost && config.from() != null && !config.from().isBlank();
    }

    @Override
    public String configurationHint() {
        return "Set MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD and MAIL_FROM.";
    }

    @Override
    public SendResult send(OutboundMessage message) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || !isConfigured()) {
            return SendResult.permanent("SMTP is not configured.");
        }
        try {
            MimeMessage mime = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
            helper.setFrom(config.from(), config.fromName());
            helper.setTo(message.to());
            helper.setSubject(message.subject() == null ? "Message" : message.subject());
            helper.setText(message.body(), renderer.render(message.subject(), message.body()));
            sender.send(mime);
            return SendResult.ok(mime.getMessageID());
        } catch (MailAuthenticationException ex) {
            return SendResult.permanent("SMTP login failed: " + ex.getMessage());
        } catch (MailParseException | MessagingException | UnsupportedEncodingException ex) {
            return SendResult.permanent("The e-mail could not be built: " + ex.getMessage());
        } catch (MailSendException ex) {
            return SendResult.retry("SMTP send failed: " + rootMessage(ex));
        } catch (MailException ex) {
            return SendResult.retry("Mail error: " + rootMessage(ex));
        }
    }

    private static String rootMessage(Throwable ex) {
        Throwable t = ex;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        String m = t.getMessage();
        return m == null ? t.getClass().getSimpleName() : (m.length() > 300 ? m.substring(0, 300) : m);
    }
}
