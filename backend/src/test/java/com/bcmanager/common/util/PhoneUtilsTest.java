package com.bcmanager.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PhoneUtilsTest {

    @Test
    void stripsFormattingAndCountryCode() {
        assertEquals("9876543210", PhoneUtils.normalize("+91 98765 43210"));
        assertEquals("9876543210", PhoneUtils.normalize("98765-43210"));
        assertEquals("9876543210", PhoneUtils.normalize("09876543210"));
    }

    @Test
    void blankBecomesNull() {
        assertNull(PhoneUtils.normalize(null));
        assertNull(PhoneUtils.normalize("  - "));
    }

    @Test
    void validatesExactlyTenDigits() {
        assertTrue(PhoneUtils.isValid("9876543210"));
        assertFalse(PhoneUtils.isValid("987654321"));
        assertFalse(PhoneUtils.isValid("71525004027"));
        assertFalse(PhoneUtils.isValid("98765abc10"));
        assertFalse(PhoneUtils.isValid(null));
    }
}
