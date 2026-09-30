package com.hamburgueria.web.dto;

import com.hamburgueria.domain.DiscountScope;
import com.hamburgueria.domain.DiscountValueType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class DiscountDtos {

    public record DiscountBody(
            @NotBlank @Size(max = 80) String name,
            @NotNull BigDecimal value,
            @NotNull DiscountValueType valueType,
            @NotNull DiscountScope scope,
            Boolean active,
            @NotNull LocalDate startsOn,
            LocalDate endsOn,
            BigDecimal minOrderAmount,
            List<Long> categoryIds) {}

    public record ActivePatch(@NotNull Boolean active) {}

    public record DiscountResponse(
            Long id,
            String name,
            BigDecimal value,
            DiscountValueType valueType,
            DiscountScope scope,
            boolean active,
            LocalDate startsOn,
            LocalDate endsOn,
            BigDecimal minOrderAmount,
            List<Long> categoryIds,
            List<String> categoryNames) {}
}
