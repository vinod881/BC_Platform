package com.bcmanager.common.util;

public final class TextUtils {

    private TextUtils() {
    }

    /** Trims the text and returns null when nothing is left. */
    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Escapes the SQL LIKE wildcards so that user typed search text is matched literally. Use with
     * {@code like ... escape '\'} in queries.
     */
    public static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
