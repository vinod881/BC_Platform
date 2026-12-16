package com.bcmanager.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

class BcDatesTest {

    @Test
    void clampsDayToShortMonths() {
        assertEquals(LocalDate.of(2027, 2, 28), BcDates.dateInMonth(YearMonth.of(2027, 2), 31));
        assertEquals(LocalDate.of(2028, 2, 29), BcDates.dateInMonth(YearMonth.of(2028, 2), 31));
        assertEquals(LocalDate.of(2026, 11, 5), BcDates.dateInMonth(YearMonth.of(2026, 11), 5));
    }

    @Test
    void rejectsInvalidDay() {
        assertThrows(IllegalArgumentException.class, () -> BcDates.dateInMonth(YearMonth.of(2026, 11), 0));
        assertThrows(IllegalArgumentException.class, () -> BcDates.dateInMonth(YearMonth.of(2026, 11), 32));
    }

    @Test
    void buildsConsecutiveMonthsAcrossYears() {
        List<YearMonth> months = BcDates.months(YearMonth.of(2026, 11), 30);
        assertEquals(30, months.size());
        assertEquals(YearMonth.of(2026, 11), months.get(0));
        assertEquals(YearMonth.of(2027, 1), months.get(2));
        assertEquals(YearMonth.of(2029, 4), months.get(29));
    }

    @Test
    void rejectsBadCounts() {
        assertThrows(IllegalArgumentException.class, () -> BcDates.months(YearMonth.of(2026, 11), 0));
        assertThrows(IllegalArgumentException.class, () -> BcDates.months(YearMonth.of(2026, 11), 121));
        assertThrows(IllegalArgumentException.class, () -> BcDates.months(null, 5));
    }
}
