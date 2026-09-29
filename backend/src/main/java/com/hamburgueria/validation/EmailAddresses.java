package com.hamburgueria.validation;

import com.hamburgueria.web.ApiException;
import java.util.regex.Pattern;

public final class EmailAddresses {

    public static final int MAX_LENGTH = 255;
    public static final int MAX_LOCAL_LENGTH = 64;
    public static final String INVALID_MESSAGE = "Digite um e-mail válido.";
    public static final String TOO_LONG_MESSAGE = "E-mail muito longo";

    private static final Pattern LOCAL_CHARS = Pattern.compile("[a-z0-9._%+-]+");
    private static final Pattern DOMAIN_LABEL = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    private EmailAddresses() {}

    public static String normalize(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase();
    }

    public static boolean isValid(String raw) {
        String email = normalize(raw);
        return email.length() <= MAX_LENGTH && isNormalizedValid(email);
    }

    public static String requireValid(String raw) {
        String email = normalize(raw);
        if (email.length() > MAX_LENGTH) {
            throw new ApiException(400, TOO_LONG_MESSAGE);
        }
        if (!isNormalizedValid(email)) {
            throw new ApiException(400, INVALID_MESSAGE);
        }
        return email;
    }

    static boolean isNormalizedValid(String email) {
        if (email.isEmpty()) {
            return false;
        }
        int at = email.indexOf('@');
        if (at <= 0 || at != email.lastIndexOf('@') || at == email.length() - 1) {
            return false;
        }
        return isLocalPartValid(email.substring(0, at)) && isDomainValid(email.substring(at + 1));
    }

    private static boolean isLocalPartValid(String local) {
        if (local.isEmpty() || local.length() > MAX_LOCAL_LENGTH) {
            return false;
        }
        if (local.startsWith(".") || local.endsWith(".") || local.contains("..")) {
            return false;
        }
        return LOCAL_CHARS.matcher(local).matches();
    }

    private static boolean isDomainValid(String domain) {
        if (domain.isEmpty()
                || domain.length() > 253
                || !domain.contains(".")
                || domain.startsWith(".")
                || domain.endsWith(".")
                || domain.contains("..")) {
            return false;
        }
        String[] labels = domain.split("\\.", -1);
        if (labels.length < 2) {
            return false;
        }
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63 || !DOMAIN_LABEL.matcher(label).matches()) {
                return false;
            }
        }
        return labels[labels.length - 1].length() >= 2;
    }
}
