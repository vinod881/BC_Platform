package com.bcmanager.settings;

import com.bcmanager.audit.AuditService;
import com.bcmanager.common.exception.BadRequestException;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingService {

    public static final String ORGANIZATION_NAME = "organization.name";
    public static final String REMINDERS_ENABLED = "reminders.enabled";
    public static final String BACKUP_AUTO = "backup.auto.enabled";
    public static final String BACKUP_RETENTION = "backup.retention.count";
    public static final String AUTO_LOCK = "locks.auto.past.months";

    public static final String WHATSAPP_ENABLED = "messaging.whatsapp.enabled";
    public static final String EMAIL_ENABLED = "messaging.email.enabled";
    public static final String WHATSAPP_PROVIDER = "messaging.whatsapp.provider";
    public static final String TIMEZONE = "messaging.timezone";
    public static final String DEFAULT_LANGUAGE = "messaging.default.language";
    public static final String REMINDER_TIME = "reminder.time";
    public static final String BC_DAYS_BEFORE = "reminder.bc.days.before";
    public static final String DUE_DAYS_BEFORE = "reminder.due.days.before";
    public static final String FINAL_DAYS_AFTER = "reminder.final.days.after";
    public static final String FINE_ENABLED = "fine.enabled";
    public static final String FINE_AMOUNT = "fine.amount";
    public static final String RETRY_COUNT = "retry.count";
    public static final String REPORT_ENABLED = "report.monthly.enabled";
    public static final String REPORT_EMAILS = "report.monthly.emails";

    private static final Map<String, String> DEFAULTS = Map.ofEntries(
            Map.entry(ORGANIZATION_NAME, "BC Office"),
            Map.entry(REMINDERS_ENABLED, "true"),
            Map.entry(BACKUP_AUTO, "true"),
            Map.entry(BACKUP_RETENTION, "14"),
            Map.entry(AUTO_LOCK, "true"),
            Map.entry(WHATSAPP_ENABLED, "true"),
            Map.entry(EMAIL_ENABLED, "true"),
            Map.entry(WHATSAPP_PROVIDER, "meta"),
            Map.entry(TIMEZONE, "Asia/Kolkata"),
            Map.entry(DEFAULT_LANGUAGE, "EN"),
            Map.entry(REMINDER_TIME, "09:00"),
            Map.entry(BC_DAYS_BEFORE, "1"),
            Map.entry(DUE_DAYS_BEFORE, "0"),
            Map.entry(FINAL_DAYS_AFTER, "1"),
            Map.entry(FINE_ENABLED, "true"),
            Map.entry(FINE_AMOUNT, "1000"),
            Map.entry(RETRY_COUNT, "3"),
            Map.entry(REPORT_ENABLED, "true"),
            Map.entry(REPORT_EMAILS, ""));

    private static final Map<String, Predicate<String>> RULES = Map.ofEntries(
            Map.entry(ORGANIZATION_NAME, v -> !v.isBlank() && v.length() <= 80),
            Map.entry(REMINDERS_ENABLED, SettingService::isBoolean),
            Map.entry(BACKUP_AUTO, SettingService::isBoolean),
            Map.entry(BACKUP_RETENTION, v -> isIntBetween(v, 1, 365)),
            Map.entry(AUTO_LOCK, SettingService::isBoolean),
            Map.entry(WHATSAPP_ENABLED, SettingService::isBoolean),
            Map.entry(EMAIL_ENABLED, SettingService::isBoolean),
            Map.entry(WHATSAPP_PROVIDER, v -> v.matches("[a-z0-9_-]{2,30}")),
            Map.entry(TIMEZONE, SettingService::isZone),
            Map.entry(DEFAULT_LANGUAGE, v -> v.matches("[A-Z]{2,3}")),
            Map.entry(REMINDER_TIME, v -> v.matches("([01]\\d|2[0-3]):[0-5]\\d")),
            Map.entry(BC_DAYS_BEFORE, v -> isIntBetween(v, 0, 30)),
            Map.entry(DUE_DAYS_BEFORE, v -> isIntBetween(v, 0, 30)),
            Map.entry(FINAL_DAYS_AFTER, v -> isIntBetween(v, 1, 30)),
            Map.entry(FINE_ENABLED, SettingService::isBoolean),
            Map.entry(FINE_AMOUNT, v -> isIntBetween(v, 0, 1_000_000)),
            Map.entry(RETRY_COUNT, v -> isIntBetween(v, 0, 10)),
            Map.entry(REPORT_ENABLED, SettingService::isBoolean),
            Map.entry(REPORT_EMAILS, SettingService::isEmailList));

    private final SettingRepository repository;
    private final AuditService auditService;

    public SettingService(SettingRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Map<String, String> getAll() {
        Map<String, String> result = new TreeMap<>(DEFAULTS);
        repository.findAll().forEach(s -> result.put(s.getSettingKey(), s.getSettingValue()));
        return result;
    }

    @Transactional(readOnly = true)
    public String getString(String key) {
        return repository.findById(key).map(Setting::getSettingValue).orElse(DEFAULTS.get(key));
    }

    @Transactional(readOnly = true)
    public boolean getBoolean(String key) {
        return Boolean.parseBoolean(getString(key));
    }

    @Transactional(readOnly = true)
    public int getInt(String key) {
        return Integer.parseInt(getString(key));
    }

    @Transactional
    public Map<String, String> update(Map<String, String> values) {
        for (Map.Entry<String, String> entry : values.entrySet()) {
            Predicate<String> rule = RULES.get(entry.getKey());
            if (rule == null) {
                throw new BadRequestException("Unknown setting '" + entry.getKey() + "'.");
            }
            String value = entry.getValue() == null ? "" : entry.getValue().trim();
            if (!rule.test(value)) {
                throw new BadRequestException("The value for '" + entry.getKey() + "' is not valid.");
            }
            Setting setting = repository.findById(entry.getKey()).orElse(null);
            if (setting == null) {
                repository.save(new Setting(entry.getKey(), value));
            } else {
                setting.changeValue(value);
                repository.save(setting);
            }
        }
        auditService.log("SETTINGS_UPDATED", "Settings", null, String.join(", ", values.keySet()));
        return getAll();
    }

    private static boolean isZone(String v) {
        try {
            java.time.ZoneId.of(v);
            return true;
        } catch (java.time.DateTimeException ex) {
            return false;
        }
    }

    /** Empty, or up to 10 comma separated e-mail addresses. */
    private static boolean isEmailList(String v) {
        if (v.isBlank()) {
            return true;
        }
        String[] parts = v.split(",");
        if (parts.length > 10) {
            return false;
        }
        for (String part : parts) {
            if (!part.trim().matches("[^@\\s,]+@[^@\\s,]+\\.[^@\\s,]+")) {
                return false;
            }
        }
        return true;
    }

    private static boolean isBoolean(String v) {
        return "true".equals(v) || "false".equals(v);
    }

    private static boolean isIntBetween(String v, int min, int max) {
        try {
            int n = Integer.parseInt(v);
            return n >= min && n <= max;
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}
