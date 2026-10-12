package com.hamburgueria.service;

import com.hamburgueria.web.ApiException;
import java.util.regex.Pattern;

public final class StoreSlugs {

    public static final int MAX_LENGTH = 80;
    private static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");

    private StoreSlugs() {
    }

    public static boolean isValid(String slug) {
        return slug != null && slug.length() <= MAX_LENGTH && SLUG.matcher(slug).matches();
    }

    public static String requireValid(String slug) {
        if (!isValid(slug)) {
            throw new ApiException(400, "Slug inválido");
        }
        return slug;
    }
}
