package com.bcmanager.messaging;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/** Number and date formats used inside messages. */
final class Fmt {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private Fmt() {
    }

    /** 7500.00 becomes "7500", 7500.50 becomes "7500.50". */
    static String money(BigDecimal value) {
        BigDecimal v = value == null ? BigDecimal.ZERO : value;
        return v.stripTrailingZeros().scale() <= 0 ? v.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() : v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    static String date(LocalDate d) {
        return d.format(DAY);
    }

    static String month(YearMonth m) {
        return m.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + m.getYear();
    }
}
