package com.hamburgueria.service;

import com.hamburgueria.web.ApiException;

public final class IdempotencyKeyValidator {

    private IdempotencyKeyValidator() {
    }

    public static String validate(String key) {
        if (key == null || key.isEmpty()) {
            throw new ApiException(400, "Idempotency-Key é obrigatória");
        }
        if (key.length() > 64) {
            throw new ApiException(400, "Idempotency-Key inválida");
        }
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (c <= 32 || c > 126) {
                throw new ApiException(400, "Idempotency-Key inválida");
            }
        }
        return key;
    }
}
