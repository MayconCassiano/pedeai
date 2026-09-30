package com.hamburgueria.service;

import com.hamburgueria.domain.Discount;
import com.hamburgueria.domain.DiscountScope;
import com.hamburgueria.domain.DiscountValueType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Applies at most one discount: the eligible rule with the greatest savings.
 * Ties keep the discount with the lower id. Amounts are always clamped to [0, eligible].
 */
public final class DiscountCalculator {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private DiscountCalculator() {
    }

    public record QuoteLine(Long productId, Long categoryId, BigDecimal productAmount, BigDecimal extrasAmount) {
        public BigDecimal lineTotal() {
            return safe(productAmount).add(safe(extrasAmount));
        }
    }

    public record AppliedDiscount(Long id, String name, BigDecimal amount) {
        public static AppliedDiscount none() {
            return new AppliedDiscount(null, null, ZERO);
        }

        public boolean applied() {
            return amount != null && amount.compareTo(BigDecimal.ZERO) > 0;
        }
    }

    public static AppliedDiscount choose(List<Discount> discounts, List<QuoteLine> lines, LocalDate today) {
        BigDecimal subtotal = lines.stream()
                .map(QuoteLine::lineTotal)
                .reduce(ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        AppliedDiscount best = AppliedDiscount.none();
        if (discounts == null || discounts.isEmpty()) {
            return best;
        }
        for (Discount discount : discounts) {
            if (!isCurrent(discount, today)) {
                continue;
            }
            BigDecimal eligible = eligibleAmount(discount, lines, subtotal);
            if (!meetsMinPurchase(discount, eligible)) {
                continue;
            }
            BigDecimal amount = compute(discount, lines, subtotal);
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            if (isBetter(discount, amount, best)) {
                best = new AppliedDiscount(discount.getId(), discount.getName(), amount);
            }
        }
        return best;
    }

    static boolean isCurrent(Discount discount, LocalDate today) {
        if (discount == null || !discount.isActive() || discount.getStartsOn() == null || today == null) {
            return false;
        }
        if (today.isBefore(discount.getStartsOn())) {
            return false;
        }
        return discount.getEndsOn() == null || !today.isAfter(discount.getEndsOn());
    }

    static boolean meetsMinPurchase(Discount discount, BigDecimal eligible) {
        BigDecimal min = discount.getMinOrderAmount();
        return min == null || min.compareTo(BigDecimal.ZERO) <= 0 || safe(eligible).compareTo(min) >= 0;
    }

    static BigDecimal compute(Discount discount, List<QuoteLine> lines, BigDecimal subtotal) {
        BigDecimal eligible = eligibleAmount(discount, lines, subtotal);
        if (eligible.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO;
        }
        BigDecimal raw = rawAmount(discount, eligible);
        if (raw.compareTo(BigDecimal.ZERO) < 0) {
            return ZERO;
        }
        if (raw.compareTo(eligible) > 0) {
            return eligible.setScale(2, RoundingMode.HALF_UP);
        }
        return raw.setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal eligibleAmount(Discount discount, List<QuoteLine> lines, BigDecimal subtotal) {
        if (discount.getScope() == DiscountScope.ORDER) {
            return safe(subtotal).setScale(2, RoundingMode.HALF_UP);
        }
        Set<Long> categoryIds = discount.getCategories() == null
                ? Set.of()
                : discount.getCategories().stream()
                        .filter(category -> category != null && category.getId() != null)
                        .map(category -> category.getId())
                        .collect(Collectors.toSet());
        if (categoryIds.isEmpty()) {
            return ZERO;
        }
        return lines.stream()
                .filter(line -> line.categoryId() != null && categoryIds.contains(line.categoryId()))
                .map(line -> safe(line.productAmount()))
                .reduce(ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal rawAmount(Discount discount, BigDecimal eligible) {
        BigDecimal value = safe(discount.getValue());
        if (discount.getValueType() == DiscountValueType.PERCENT) {
            return eligible.multiply(value).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static boolean isBetter(Discount discount, BigDecimal amount, AppliedDiscount current) {
        int cmp = amount.compareTo(current.amount());
        if (cmp > 0) {
            return true;
        }
        if (cmp < 0 || current.id() == null || discount.getId() == null) {
            return false;
        }
        return discount.getId() < current.id();
    }

    private static BigDecimal safe(BigDecimal value) {
        return value == null ? ZERO : value;
    }
}
