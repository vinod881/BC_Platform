package com.bcmanager.auth;

import com.bcmanager.common.exception.BadRequestException;

public final class PasswordPolicy {

    private PasswordPolicy() {
    }

    /** At least 10 characters with an upper case letter, a lower case letter and a digit. */
    public static void check(String password) {
        boolean ok = password != null && password.length() >= 10 && password.length() <= 100
                && password.chars().anyMatch(Character::isUpperCase)
                && password.chars().anyMatch(Character::isLowerCase)
                && password.chars().anyMatch(Character::isDigit);
        if (!ok) {
            throw new BadRequestException(
                    "The password must be 10 to 100 characters with an upper case letter, a lower case letter and a digit.");
        }
    }
}
