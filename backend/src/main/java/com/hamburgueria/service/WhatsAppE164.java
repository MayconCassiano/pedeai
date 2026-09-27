package com.hamburgueria.service;

import com.hamburgueria.web.ApiException;

public final class WhatsAppE164 {

    private WhatsAppE164() {}

    public static String digitsOnly(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("\\D", "");
    }

    public static String normalize(String raw) {
        String digits = digitsOnly(raw);
        if (isBrazilianLocalNumber(digits)) {
            return "55" + digits;
        }
        return digits;
    }

    public static String requireValid(String raw) {
        String digits = normalize(raw);
        if (digits.isBlank()) {
            throw new ApiException(400, "Informe o WhatsApp no formato internacional com 55");
        }
        if (!digits.startsWith("55") || digits.length() < 12 || digits.length() > 15) {
            throw new ApiException(400, "Informe o WhatsApp no formato E.164, sem + e sem espaços. Exemplo: 558199981042");
        }
        return digits;
    }

    public static String requireCustomerPhone(String raw) {
        String digits = normalize(raw);
        if (!digits.matches("55\\d{11}")) {
            throw new ApiException(400, "Telefone inválido. Use DDD + celular com 9 dígitos. Exemplo: 5581999981042");
        }
        return digits;
    }

    public static String repairExisting(String raw) {
        return normalize(raw);
    }

    public static String formatForDisplay(String raw) {
        String digits = normalize(raw);
        if (!digits.startsWith("55") || digits.length() < 12) {
            return digits;
        }
        String local = digits.substring(2);
        if (local.length() < 8) {
            return digits;
        }
        String ddd = local.substring(0, 2);
        String rest = local.substring(2);
        if (rest.length() == 9) {
            return "(" + ddd + ") " + rest.substring(0, 5) + "-" + rest.substring(5);
        }
        if (rest.length() == 8) {
            return "(" + ddd + ") " + rest.substring(0, 4) + "-" + rest.substring(4);
        }
        return digits;
    }

    static boolean isBrazilianLocalNumber(String digits) {
        return digits != null && !digits.startsWith("55") && (digits.length() == 10 || digits.length() == 11);
    }
}
