package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hamburgueria.web.ApiException;
import org.junit.jupiter.api.Test;

class IdempotencyKeyValidatorTest {

    @Test
    void rejectsBlankControlAndTooLong() {
        assertThatThrownBy(() -> IdempotencyKeyValidator.validate(null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> IdempotencyKeyValidator.validate("")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> IdempotencyKeyValidator.validate("bad key")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> IdempotencyKeyValidator.validate("a".repeat(65))).isInstanceOf(ApiException.class);
    }
}
