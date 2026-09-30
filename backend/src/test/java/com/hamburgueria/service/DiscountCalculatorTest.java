package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Discount;
import com.hamburgueria.domain.DiscountScope;
import com.hamburgueria.domain.DiscountValueType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class DiscountCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 9, 29);

    @Test
    void appliesPercentToFullSubtotalForOrderScope() {
        Discount discount = discount(1L, "10%", "10.00", DiscountValueType.PERCENT, DiscountScope.ORDER, null);
        var applied = DiscountCalculator.choose(List.of(discount), lines(burger()), TODAY);
        assertThat(applied.name()).isEqualTo("10%");
        assertThat(applied.amount()).isEqualByComparingTo("3.00");
    }

    @Test
    void categoryDiscountUsesOnlyProductAmounts() {
        Discount discount = discount(2L, "Cat 10%", "10.00", DiscountValueType.PERCENT, DiscountScope.CATEGORY, 1L);
        var applied = DiscountCalculator.choose(List.of(discount), lines(burger()), TODAY);
        assertThat(applied.amount()).isEqualByComparingTo("2.50");
    }

    @Test
    void categoryDiscountIgnoresProductsOutsideSelectedCategories() {
        Discount discount = discount(3L, "Só burger", "50.00", DiscountValueType.PERCENT, DiscountScope.CATEGORY, 1L);
        var drink = new DiscountCalculator.QuoteLine(20L, 2L, money("8.00"), money("0.00"));
        var applied = DiscountCalculator.choose(List.of(discount), lines(drink), TODAY);
        assertThat(applied.applied()).isFalse();
    }

    @Test
    void clampsFixedDiscountToEligibleAmount() {
        Discount discount = discount(4L, "Fixo alto", "80.00", DiscountValueType.FIXED, DiscountScope.ORDER, null);
        var applied = DiscountCalculator.choose(List.of(discount), lines(burger()), TODAY);
        assertThat(applied.amount()).isEqualByComparingTo("30.00");
    }

    @Test
    void neverAppliesNegativeOrZeroSavings() {
        Discount discount = discount(5L, "Zero", "0.01", DiscountValueType.PERCENT, DiscountScope.CATEGORY, 9L);
        var applied = DiscountCalculator.choose(List.of(discount), lines(burger()), TODAY);
        assertThat(applied.amount()).isEqualByComparingTo("0.00");
        assertThat(applied.applied()).isFalse();
    }

    @Test
    void picksGreatestSavingsAndBreaksTiesByLowerId() {
        Discount weaker = discount(8L, "Fraco", "2.00", DiscountValueType.FIXED, DiscountScope.ORDER, null);
        Discount strongerLate = discount(20L, "Forte tarde", "5.00", DiscountValueType.FIXED, DiscountScope.ORDER, null);
        Discount strongerEarly = discount(9L, "Forte cedo", "5.00", DiscountValueType.FIXED, DiscountScope.ORDER, null);
        var applied = DiscountCalculator.choose(List.of(weaker, strongerLate, strongerEarly), lines(burger()), TODAY);
        assertThat(applied.id()).isEqualTo(9L);
        assertThat(applied.name()).isEqualTo("Forte cedo");
        assertThat(applied.amount()).isEqualByComparingTo("5.00");
    }

    @Test
    void appliesWhenEligibleEqualsMinAndDropsBelow() {
        Discount discount = discount(15L, "10% min 50", "10.00", DiscountValueType.PERCENT, DiscountScope.ORDER, null);
        discount.setMinOrderAmount(money("50.00"));
        var below = new DiscountCalculator.QuoteLine(10L, 1L, money("25.00"), money("0.00"));
        var exact = new DiscountCalculator.QuoteLine(10L, 1L, money("50.00"), money("0.00"));
        var above = new DiscountCalculator.QuoteLine(10L, 1L, money("60.00"), money("0.00"));

        assertThat(DiscountCalculator.choose(List.of(discount), lines(below), TODAY).applied()).isFalse();

        var atMin = DiscountCalculator.choose(List.of(discount), lines(exact), TODAY);
        assertThat(atMin.applied()).isTrue();
        assertThat(atMin.amount()).isEqualByComparingTo("5.00");

        var over = DiscountCalculator.choose(List.of(discount), lines(above), TODAY);
        assertThat(over.applied()).isTrue();
        assertThat(over.amount()).isEqualByComparingTo("6.00");
    }

    @Test
    void minPurchaseUsesEligibleAmountNotCartSubtotal() {
        Discount discount = discount(16L, "Cat min 50", "10.00", DiscountValueType.PERCENT, DiscountScope.CATEGORY, 1L);
        discount.setMinOrderAmount(money("50.00"));
        var burger = new DiscountCalculator.QuoteLine(10L, 1L, money("45.00"), money("10.00"));
        var drink = new DiscountCalculator.QuoteLine(20L, 2L, money("20.00"), money("0.00"));
        assertThat(DiscountCalculator.choose(List.of(discount), lines(burger, drink), TODAY).applied()).isFalse();

        var enoughBurger = new DiscountCalculator.QuoteLine(10L, 1L, money("50.00"), money("10.00"));
        var applied = DiscountCalculator.choose(List.of(discount), lines(enoughBurger, drink), TODAY);
        assertThat(applied.amount()).isEqualByComparingTo("5.00");
    }

    @Test
    void skipsInactiveOutsideWindowOrBelowMinPurchase() {
        Discount inactive = discount(11L, "Inativo", "10.00", DiscountValueType.FIXED, DiscountScope.ORDER, null);
        inactive.setActive(false);
        Discount future = discount(12L, "Futuro", "10.00", DiscountValueType.FIXED, DiscountScope.ORDER, null);
        future.setStartsOn(TODAY.plusDays(1));
        Discount expired = discount(13L, "Expirado", "10.00", DiscountValueType.FIXED, DiscountScope.ORDER, null);
        expired.setEndsOn(TODAY.minusDays(1));
        Discount min = discount(14L, "Mínimo", "10.00", DiscountValueType.FIXED, DiscountScope.ORDER, null);
        min.setMinOrderAmount(money("40.00"));
        var applied = DiscountCalculator.choose(List.of(inactive, future, expired, min), lines(burger()), TODAY);
        assertThat(applied.applied()).isFalse();
    }

    private static DiscountCalculator.QuoteLine burger() {
        return new DiscountCalculator.QuoteLine(10L, 1L, money("25.00"), money("5.00"));
    }

    private static List<DiscountCalculator.QuoteLine> lines(DiscountCalculator.QuoteLine... values) {
        return List.of(values);
    }

    private static Discount discount(
            Long id,
            String name,
            String value,
            DiscountValueType type,
            DiscountScope scope,
            Long categoryId) {
        Discount discount = new Discount();
        ReflectionTestUtils.setField(discount, "id", id);
        discount.setName(name);
        discount.setValue(money(value));
        discount.setValueType(type);
        discount.setScope(scope);
        discount.setActive(true);
        discount.setStartsOn(TODAY.minusDays(1));
        discount.setEndsOn(TODAY.plusDays(1));
        if (categoryId != null) {
            Category category = new Category();
            ReflectionTestUtils.setField(category, "id", categoryId);
            category.setName("Cat " + categoryId);
            discount.setCategories(Set.of(category));
        }
        return discount;
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }
}
