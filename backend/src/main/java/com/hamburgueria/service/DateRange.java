package com.hamburgueria.service;

import com.hamburgueria.web.ApiException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public record DateRange(LocalDate from, LocalDate to) {

    public static DateRange parse(String fromRaw, String toRaw) {
        if (fromRaw == null || fromRaw.isBlank() || toRaw == null || toRaw.isBlank()) {
            throw new ApiException(400, "Informe o período inicial e final");
        }
        LocalDate from;
        LocalDate to;
        try {
            from = LocalDate.parse(fromRaw.trim());
            to = LocalDate.parse(toRaw.trim());
        } catch (DateTimeParseException ex) {
            throw new ApiException(400, "Período inválido");
        }
        if (from.isAfter(to)) {
            throw new ApiException(400, "A data inicial não pode ser posterior à data final");
        }
        return new DateRange(from, to);
    }
}
