package com.bcmanager.common.util;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Calendar rules shared by the BC schedule: month sequences and day-of-month dates. */
public final class BcDates {

    public static final int MAX_MONTHS = 120;

    private BcDates() {
    }

    /** The given day in a month, clamped to the last day when the month is shorter (day 31 in April is 30 April). */
    public static LocalDate dateInMonth(YearMonth month, int day) {
        if (day < 1 || day > 31) {
            throw new IllegalArgumentException("Day of month must be between 1 and 31.");
        }
        return month.atDay(Math.min(day, month.lengthOfMonth()));
    }

    /** {@code count} consecutive months beginning with {@code first}. */
    public static List<YearMonth> months(YearMonth first, int count) {
        if (first == null) {
            throw new IllegalArgumentException("The first month is required.");
        }
        if (count < 1 || count > MAX_MONTHS) {
            throw new IllegalArgumentException("Number of months must be between 1 and " + MAX_MONTHS + ".");
        }
        List<YearMonth> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(first.plusMonths(i));
        }
        return List.copyOf(result);
    }
}
