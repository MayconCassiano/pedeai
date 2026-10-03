package com.hamburgueria.service;

import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Product;
import java.util.List;

/**
 * Same extra-selection rules used by the public catalog and by order validation.
 * Empty {@code product_extras} means every extra of the product category.
 */
public final class CatalogExtrasResolver {

    private CatalogExtrasResolver() {
    }

    public static List<Extra> extrasForProduct(Product product, List<Extra> allExtras, List<Extra> linkedExtras) {
        if (product == null || product.getCategory() == null) {
            return List.of();
        }
        Long categoryId = product.getCategory().getId();
        List<Extra> candidates = linkedExtras == null || linkedExtras.isEmpty() ? allExtras : linkedExtras;
        return candidates.stream()
                .filter(extra -> extra.isActive() && extra.isAvailable())
                .filter(extra -> extra.getCategory() != null && categoryId.equals(extra.getCategory().getId()))
                .toList();
    }
}
