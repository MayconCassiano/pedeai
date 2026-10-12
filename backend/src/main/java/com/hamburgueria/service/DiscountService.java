package com.hamburgueria.service;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Discount;
import com.hamburgueria.domain.DiscountScope;
import com.hamburgueria.domain.DiscountValueType;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.CategoryRepository;
import com.hamburgueria.repository.DiscountRepository;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.CatalogDtos;
import com.hamburgueria.web.dto.DiscountDtos;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DiscountService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final DiscountRepository discountRepository;
    private final CategoryRepository categoryRepository;
    private final StoreContext storeContext;
    private final Clock clock;
    private final ZoneId zoneId;

    public DiscountService(
            DiscountRepository discountRepository,
            CategoryRepository categoryRepository,
            StoreContext storeContext,
            Clock clock,
            ZoneId zoneId) {
        this.discountRepository = discountRepository;
        this.categoryRepository = categoryRepository;
        this.storeContext = storeContext;
        this.clock = clock;
        this.zoneId = zoneId;
    }

    @Transactional(readOnly = true)
    public List<DiscountDtos.DiscountResponse> list() {
        return list(legacyStore());
    }

    @Transactional(readOnly = true)
    public List<DiscountDtos.DiscountResponse> list(Store store) {
        return discountRepository.findAllWithCategoriesByStoreId(store.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public DiscountDtos.DiscountResponse create(DiscountDtos.DiscountBody body) {
        return create(legacyStore(), body);
    }

    @Transactional
    public DiscountDtos.DiscountResponse create(Store store, DiscountDtos.DiscountBody body) {
        Discount discount = new Discount();
        discount.setStore(store);
        apply(discount, body);
        return toResponse(discountRepository.save(discount));
    }

    @Transactional
    public DiscountDtos.DiscountResponse update(Long id, DiscountDtos.DiscountBody body) {
        return update(legacyStore(), id, body);
    }

    @Transactional
    public DiscountDtos.DiscountResponse update(Store store, Long id, DiscountDtos.DiscountBody body) {
        Discount discount = requireDiscount(store, id);
        apply(discount, body);
        return toResponse(discount);
    }

    @Transactional
    public DiscountDtos.DiscountResponse setActive(Long id, boolean active) {
        return setActive(legacyStore(), id, active);
    }

    @Transactional
    public DiscountDtos.DiscountResponse setActive(Store store, Long id, boolean active) {
        Discount discount = requireDiscount(store, id);
        discount.setActive(active);
        return toResponse(discount);
    }

    @Transactional
    public void delete(Long id) {
        delete(legacyStore(), id);
    }

    @Transactional
    public void delete(Store store, Long id) {
        Discount discount = requireDiscount(store, id);
        discountRepository.delete(discount);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.PublicDiscount> currentPublic() {
        return currentPublic(legacyStore());
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.PublicDiscount> currentPublic(Store store) {
        LocalDate today = LocalDate.now(clock.withZone(zoneId));
        return discountRepository.findActiveWithCategoriesByStoreId(store.getId()).stream()
                .filter(discount -> DiscountCalculator.isCurrent(discount, today))
                .map(this::toPublic)
                .toList();
    }

    @Transactional(readOnly = true)
    public DiscountCalculator.AppliedDiscount quote(
            List<PublicCreateOrderRequest.Item> items,
            Map<Long, Product> products,
            Map<Long, Extra> extras,
            LocalDate today) {
        List<DiscountCalculator.QuoteLine> lines = quoteLines(items, products, extras);
        Long storeId = storeIdOf(products);
        return DiscountCalculator.choose(
                discountRepository.findActiveWithCategoriesByStoreId(storeId), lines, today);
    }

    public static List<DiscountCalculator.QuoteLine> quoteLines(
            List<PublicCreateOrderRequest.Item> items,
            Map<Long, Product> products,
            Map<Long, Extra> extras) {
        List<DiscountCalculator.QuoteLine> lines = new ArrayList<>();
        for (PublicCreateOrderRequest.Item item : items) {
            Product product = products.get(item.getProductId());
            BigDecimal productAmount = product.getPrice()
                    .multiply(BigDecimal.valueOf(item.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal extrasAmount = ZERO;
            if (item.getExtras() != null) {
                for (PublicCreateOrderRequest.ExtraQty extraQty : item.getExtras()) {
                    Extra extra = extras.get(extraQty.getExtraId());
                    extrasAmount = extrasAmount.add(
                            extra.getPrice().multiply(BigDecimal.valueOf(extraQty.getQuantity())));
                }
            }
            extrasAmount = extrasAmount.setScale(2, RoundingMode.HALF_UP);
            Long categoryId = product.getCategory() == null ? null : product.getCategory().getId();
            lines.add(new DiscountCalculator.QuoteLine(product.getId(), categoryId, productAmount, extrasAmount));
        }
        return lines;
    }

    private void apply(Discount discount, DiscountDtos.DiscountBody body) {
        String name = body.name() == null ? "" : body.name().trim();
        if (name.isEmpty() || name.length() > 80) {
            throw new ApiException(400, "Nome do desconto inválido");
        }
        if (body.value() == null || body.value().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(400, "Valor do desconto deve ser maior que zero");
        }
        if (body.valueType() == DiscountValueType.PERCENT && body.value().compareTo(HUNDRED) > 0) {
            throw new ApiException(400, "Desconto percentual não pode ser maior que 100");
        }
        if (body.startsOn() == null) {
            throw new ApiException(400, "Data inicial é obrigatória");
        }
        if (body.endsOn() != null && body.endsOn().isBefore(body.startsOn())) {
            throw new ApiException(400, "Data final não pode ser anterior à data inicial");
        }
        if (body.minOrderAmount() != null && body.minOrderAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(400, "Valor mínimo de compra inválido");
        }
        Set<Category> categories = resolveCategories(discount.getStore(), body.scope(), body.categoryIds());
        discount.setName(name);
        discount.setValue(body.value().setScale(2, RoundingMode.HALF_UP));
        discount.setValueType(body.valueType());
        discount.setScope(body.scope());
        discount.setActive(body.active() == null || body.active());
        discount.setStartsOn(body.startsOn());
        discount.setEndsOn(body.endsOn());
        discount.setMinOrderAmount(normalizeMin(body.minOrderAmount()));
        discount.getCategories().clear();
        discount.getCategories().addAll(categories);
    }

    private Set<Category> resolveCategories(Store store, DiscountScope scope, List<Long> categoryIds) {
        if (scope != DiscountScope.CATEGORY) {
            return new LinkedHashSet<>();
        }
        if (categoryIds == null || categoryIds.isEmpty()) {
            throw new ApiException(400, "Selecione a categoria que receberá o desconto");
        }
        if (store == null || store.getId() == null) {
            throw new ApiException(500, "Loja não configurada");
        }
        Set<Category> categories = new LinkedHashSet<>();
        for (Long categoryId : new LinkedHashSet<>(categoryIds)) {
            if (categoryId == null) {
                throw new ApiException(400, "Categoria inválida");
            }
            Category category = categoryRepository.findById(categoryId)
                    .orElseThrow(() -> new ApiException(400, "Categoria não encontrada"));
            if (category.getStore() == null || !store.getId().equals(category.getStore().getId())) {
                throw new ApiException(400, "Categoria não encontrada");
            }
            categories.add(category);
        }
        return categories;
    }

    private Store legacyStore() {
        return storeContext.requireLegacyStore();
    }

    private Discount requireDiscount(Store store, Long id) {
        Discount discount = discountRepository.findByIdWithCategories(id)
                .orElseThrow(() -> new ApiException(404, "Desconto não encontrado"));
        if (store == null
                || store.getId() == null
                || discount.getStore() == null
                || !store.getId().equals(discount.getStore().getId())) {
            throw new ApiException(404, "Desconto não encontrado");
        }
        return discount;
    }

    private static Long storeIdOf(Map<Long, Product> products) {
        Long storeId = null;
        for (Product product : products.values()) {
            if (product.getStore() == null || product.getStore().getId() == null) {
                throw new ApiException(400, "Produto não encontrado");
            }
            Long current = product.getStore().getId();
            if (storeId == null) {
                storeId = current;
            } else if (!storeId.equals(current)) {
                throw new ApiException(400, "Pedido não pode misturar lojas");
            }
        }
        if (storeId == null) {
            throw new ApiException(400, "Pedido sem itens");
        }
        return storeId;
    }

    private static BigDecimal normalizeMin(BigDecimal min) {
        if (min == null) {
            return null;
        }
        return min.setScale(2, RoundingMode.HALF_UP);
    }

    private CatalogDtos.PublicDiscount toPublic(Discount discount) {
        List<Long> ids = discount.getCategories().stream().map(Category::getId).sorted().toList();
        List<String> names = discount.getCategories().stream().map(Category::getName).sorted().toList();
        return new CatalogDtos.PublicDiscount(
                discount.getName(),
                discount.getValueType().name(),
                discount.getValue(),
                discount.getScope().name(),
                ids,
                names,
                discount.getMinOrderAmount());
    }

    private DiscountDtos.DiscountResponse toResponse(Discount discount) {
        List<Long> ids = discount.getCategories().stream().map(Category::getId).sorted().toList();
        List<String> names = discount.getCategories().stream().map(Category::getName).sorted().toList();
        return new DiscountDtos.DiscountResponse(
                discount.getId(),
                discount.getName(),
                discount.getValue(),
                discount.getValueType(),
                discount.getScope(),
                discount.isActive(),
                discount.getStartsOn(),
                discount.getEndsOn(),
                discount.getMinOrderAmount(),
                ids,
                names);
    }
}
