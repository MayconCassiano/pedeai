package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Product;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CatalogExtrasResolverTest {

    @Test
    void emptyLinksUseEveryActiveExtraOfTheProductCategory() {
        Category burgers = category(1L);
        Category drinks = category(2L);
        Extra bacon = extra(1L, "Bacon", burgers, true, true);
        Extra ice = extra(2L, "Gelo", drinks, true, true);
        Extra hidden = extra(3L, "Off", burgers, false, true);

        List<Extra> resolved = CatalogExtrasResolver.extrasForProduct(
                product(10L, burgers), List.of(bacon, ice, hidden), List.of());

        assertThat(resolved).extracting(Extra::getName).containsExactly("Bacon");
    }

    @Test
    void explicitLinksRestrictExtrasEvenWhenOthersShareTheCategory() {
        Category burgers = category(1L);
        Extra bacon = extra(1L, "Bacon", burgers, true, true);
        Extra cheddar = extra(2L, "Cheddar", burgers, true, true);

        List<Extra> resolved = CatalogExtrasResolver.extrasForProduct(
                product(10L, burgers), List.of(bacon, cheddar), List.of(bacon));

        assertThat(resolved).extracting(Extra::getName).containsExactly("Bacon");
    }

    @Test
    void linkedExtraFromAnotherCategoryIsExcluded() {
        Category burgers = category(1L);
        Category drinks = category(2L);
        Extra ice = extra(2L, "Gelo", drinks, true, true);

        List<Extra> resolved = CatalogExtrasResolver.extrasForProduct(
                product(10L, burgers), List.of(ice), List.of(ice));

        assertThat(resolved).isEmpty();
    }

    @Test
    void nullProductHasNoExtras() {
        assertThat(CatalogExtrasResolver.extrasForProduct(null, List.of(), List.of())).isEmpty();
    }

    private static Category category(Long id) {
        Category category = new Category();
        ReflectionTestUtils.setField(category, "id", id);
        category.setName("Cat " + id);
        return category;
    }

    private static Product product(Long id, Category category) {
        Product product = new Product();
        ReflectionTestUtils.setField(product, "id", id);
        product.setCategory(category);
        product.setName("Product " + id);
        product.setPrice(new BigDecimal("10.00"));
        return product;
    }

    private static Extra extra(Long id, String name, Category category, boolean available, boolean active) {
        Extra extra = new Extra();
        ReflectionTestUtils.setField(extra, "id", id);
        extra.setName(name);
        extra.setCategory(category);
        extra.setPrice(new BigDecimal("1.00"));
        extra.setAvailable(available);
        extra.setActive(active);
        return extra;
    }
}
