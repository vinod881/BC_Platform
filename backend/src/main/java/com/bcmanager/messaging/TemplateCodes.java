package com.bcmanager.messaging;

import java.util.LinkedHashMap;
import java.util.Map;

/** The template codes the system knows about, with a plain description shown on the template screen. */
public final class TemplateCodes {

    public static final String BC_REMINDER = "BC_REMINDER";
    public static final String BC_DAY = "BC_DAY";
    public static final String WINNER = "WINNER";
    public static final String DUE_REMINDER = "DUE_REMINDER";
    public static final String FINAL_REMINDER = "FINAL_REMINDER";
    public static final String PENDING_PAYMENT = "PENDING_PAYMENT";
    public static final String MONTHLY_REPORT = "MONTHLY_REPORT";
    public static final String GREETING_PREFIX = "GREETING_";

    /** Festivals and personal occasions that have a greeting template. */
    public static final Map<String, String> OCCASIONS = occasions();

    public static final Map<String, String> ALL = all();

    private TemplateCodes() {
    }

    private static Map<String, String> occasions() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("DIWALI", "Diwali");
        m.put("SANKRANTI", "Sankranti");
        m.put("CHRISTMAS", "Christmas");
        m.put("EID", "Eid");
        m.put("NEW_YEAR", "New Year");
        m.put("BIRTHDAY", "Birthday");
        m.put("ANNIVERSARY", "Anniversary");
        return m;
    }

    private static Map<String, String> all() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(BC_REMINDER, "BC reminder (before the BC date)");
        m.put(BC_DAY, "BC day reminder");
        m.put(WINNER, "Winner announcement");
        m.put(DUE_REMINDER, "Payment due reminder");
        m.put(FINAL_REMINDER, "Final reminder (overdue, with fine)");
        m.put(PENDING_PAYMENT, "Pending payment (WhatsApp button, with BC name and month)");
        m.put(MONTHLY_REPORT, "Monthly report e-mail (intro line)");
        OCCASIONS.forEach((k, v) -> m.put(GREETING_PREFIX + k, "Greeting: " + v));
        return m;
    }
}
