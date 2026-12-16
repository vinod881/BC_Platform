package com.bcmanager.messaging;

import com.bcmanager.settings.SettingService;
import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Component;

/** Typed, always-current view of the messaging settings. Nothing is cached, so a change applies at the next run. */
@Component
public class MessagingSettings {

    private final SettingService settings;

    public MessagingSettings(SettingService settings) {
        this.settings = settings;
    }

    public ZoneId zone() {
        try {
            return ZoneId.of(settings.getString(SettingService.TIMEZONE));
        } catch (DateTimeException ex) {
            return ZoneId.of("Asia/Kolkata");
        }
    }

    public LocalTime reminderTime() {
        try {
            return LocalTime.parse(settings.getString(SettingService.REMINDER_TIME));
        } catch (DateTimeException ex) {
            return LocalTime.of(9, 0);
        }
    }

    public int bcDaysBefore() {
        return settings.getInt(SettingService.BC_DAYS_BEFORE);
    }

    public int dueDaysBefore() {
        return settings.getInt(SettingService.DUE_DAYS_BEFORE);
    }

    public int finalDaysAfter() {
        return settings.getInt(SettingService.FINAL_DAYS_AFTER);
    }

    public boolean fineEnabled() {
        return settings.getBoolean(SettingService.FINE_ENABLED);
    }

    public java.math.BigDecimal fineAmount() {
        return new java.math.BigDecimal(settings.getString(SettingService.FINE_AMOUNT)).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public int retryCount() {
        return settings.getInt(SettingService.RETRY_COUNT);
    }

    public String defaultLanguage() {
        return settings.getString(SettingService.DEFAULT_LANGUAGE);
    }

    public String organization() {
        return settings.getString(SettingService.ORGANIZATION_NAME);
    }

    public boolean enabled(Channel channel) {
        return switch (channel) {
            case WHATSAPP -> settings.getBoolean(SettingService.WHATSAPP_ENABLED);
            case EMAIL -> settings.getBoolean(SettingService.EMAIL_ENABLED);
        };
    }


    public boolean monthlyReportEnabled() {
        return settings.getBoolean(SettingService.REPORT_ENABLED);
    }

    public List<String> reportEmails() {
        String raw = settings.getString(SettingService.REPORT_EMAILS);
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
