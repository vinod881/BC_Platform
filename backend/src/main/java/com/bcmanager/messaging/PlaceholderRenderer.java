package com.bcmanager.messaging;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces {Placeholders} in a template with values, and finds placeholders nobody defined. */
public final class PlaceholderRenderer {

    /** Every placeholder an admin may use in a template. */
    public static final Set<String> ALLOWED = Set.of("MemberName", "BCName", "BCDate", "WinnerName", "SeatNo", "Amount",
            "FineAmount", "TotalDue", "DueDate", "Month", "Organization");

    private static final Pattern TOKEN = Pattern.compile("\\{([A-Za-z]+)}");

    private PlaceholderRenderer() {
    }

    public static String render(String text, Map<String, String> values) {
        Matcher m = TOKEN.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = values.get(m.group(1));
            m.appendReplacement(out, Matcher.quoteReplacement(value == null ? m.group() : value));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** Placeholder names used in the text that are not in {@link #ALLOWED}. */
    public static Set<String> unknown(String text) {
        Set<String> result = new LinkedHashSet<>();
        Matcher m = TOKEN.matcher(text);
        while (m.find()) {
            if (!ALLOWED.contains(m.group(1))) {
                result.add(m.group(1));
            }
        }
        return result;
    }
}
