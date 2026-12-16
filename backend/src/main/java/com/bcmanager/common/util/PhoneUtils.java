package com.bcmanager.common.util;

import java.util.regex.Pattern;

/** Phone numbers are stored as exactly ten digits, with no country code, spaces or dashes. */
public final class PhoneUtils {

    private static final Pattern TEN_DIGITS = Pattern.compile("^\\d{10}$");

    private PhoneUtils() {
    }

    /**
     * Strips formatting and a leading country code (91) or trunk zero (0). Returns null for null or
     * blank input. The result may still be invalid, so check it with {@link #isValid(String)}.
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            return null;
        }
        if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        } else if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        return digits;
    }

    public static boolean isValid(String phone) {
        return phone != null && TEN_DIGITS.matcher(phone).matches();
    }
}
