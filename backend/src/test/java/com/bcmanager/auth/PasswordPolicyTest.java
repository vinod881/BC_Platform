package com.bcmanager.auth;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.bcmanager.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void acceptsStrongPassword() {
        assertDoesNotThrow(() -> PasswordPolicy.check("GoodPassw0rd"));
    }

    @Test
    void rejectsShortMissingClassesAndNull() {
        assertThrows(BadRequestException.class, () -> PasswordPolicy.check("Short1a"));
        assertThrows(BadRequestException.class, () -> PasswordPolicy.check("alllowercase123"));
        assertThrows(BadRequestException.class, () -> PasswordPolicy.check("ALLUPPERCASE123"));
        assertThrows(BadRequestException.class, () -> PasswordPolicy.check("NoDigitsHereAtAll"));
        assertThrows(BadRequestException.class, () -> PasswordPolicy.check(null));
    }
}
