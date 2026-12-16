package com.bcmanager.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TextUtilsTest {

    @Test
    void trimToNull() {
        assertNull(TextUtils.trimToNull(null));
        assertNull(TextUtils.trimToNull("   "));
        assertEquals("Ramesh", TextUtils.trimToNull("  Ramesh "));
    }

    @Test
    void escapesLikeWildcards() {
        assertEquals("50\\% off\\_now", TextUtils.escapeLike("50% off_now"));
        assertEquals("a\\\\b", TextUtils.escapeLike("a\\b"));
    }
}
