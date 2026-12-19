package com.devguard.api.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordPolicyTest {

    private final PasswordPolicy passwordPolicy = new PasswordPolicy();

    @Test
    void acceptsPasswordsWithinBcryptByteLimit() {
        assertThatCode(() -> passwordPolicy.validateBcryptLength("long-enough-password"))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsPasswordsThatExceedBcryptByteLimitForUtf8() {
        assertThatThrownBy(() -> passwordPolicy.validateBcryptLength("é".repeat(37)))
                .isInstanceOf(com.devguard.api.common.BadRequestException.class)
                .hasMessage("Password must not exceed 72 UTF-8 bytes.");
    }
}
