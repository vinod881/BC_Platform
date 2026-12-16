package com.bcmanager.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.bcmanager.collection.MonthlyCollection;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class NotificationRulesTest {

    private static MonthlyCollection collection() {
        MonthlyCollection c = new MonthlyCollection();
        ReflectionTestUtils.setField(c, "bcDate", LocalDate.of(2026, 11, 5));
        ReflectionTestUtils.setField(c, "dueDate", LocalDate.of(2026, 11, 15));
        return c;
    }

    @Test
    void picksTheRightKindForEachDay() {
        MonthlyCollection c = collection();
        assertEquals(NotificationKind.BEFORE_BC, NotificationService.kindFor(LocalDate.of(2026, 11, 4), c));
        assertEquals(NotificationKind.ON_BC, NotificationService.kindFor(LocalDate.of(2026, 11, 5), c));
        assertEquals(NotificationKind.AFTER_BC, NotificationService.kindFor(LocalDate.of(2026, 11, 6), c));
        assertNull(NotificationService.kindFor(LocalDate.of(2026, 11, 10), c));
        assertNull(NotificationService.kindFor(LocalDate.of(2026, 11, 15), c));
        assertEquals(NotificationKind.OVERDUE, NotificationService.kindFor(LocalDate.of(2026, 11, 16), c));
        assertNull(NotificationService.kindFor(LocalDate.of(2026, 11, 17), c));
        assertEquals(NotificationKind.OVERDUE, NotificationService.kindFor(LocalDate.of(2026, 11, 18), c));
        assertEquals(NotificationKind.OVERDUE, NotificationService.kindFor(LocalDate.of(2026, 11, 22), c));
    }
}
