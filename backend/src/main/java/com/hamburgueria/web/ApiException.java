package com.hamburgueria.web;

import java.util.List;

public class ApiException extends RuntimeException {
    private final int status;
    private final List<String> details;

    public ApiException(int status, String message) {
        this(status, message, List.of());
    }

    public ApiException(int status, String message, List<String> details) {
        super(message);
        this.status = status;
        this.details = details == null ? List.of() : List.copyOf(details);
    }

    public static ApiException stockShortages(List<String> lines) {
        return new ApiException(409, String.join("\n", lines), lines);
    }

    public int getStatus() {
        return status;
    }

    public List<String> getDetails() {
        return details;
    }
}
