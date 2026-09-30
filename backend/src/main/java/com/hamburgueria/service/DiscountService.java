package com.hamburgueria.service;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Discount;
import com.hamburgueria.domain.DiscountScope;
import com.hamburgueria.domain.DiscountValueType;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Product;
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
    private final Clock clock;
    private final ZoneId zoneId;

    public DiscountService(
            DiscountRepository discountRepository,
            CategoryRepository categoryRepository,
            Clock clock,
            ZoneId zoneId) {
        this.discountRepository = discountRepository;
        this.categoryRepository = categoryRepository;
        this.clock = clock;
        this.zoneId = zoneId;
    }

    @Transactional(readOnly = true)
    public List<DiscountDtos.DiscountResponse> list() {
        return discountRepository.findAllWithCategories().stream().map(this::toResponse).toList();
    }

    @Transactional
    public DiscountDtos.DiscountResponse create(DiscountDtos.DiscountBody body) {
        Discount discount = new Discount();
        apply(discount, body);
        return toResponse(discountRepository.save(discount));
    }

    @Transactional
    public DiscountDtos.DiscountResponse update(Long id, DiscountDtos.DiscountBody body) {
        Discount discount = discountRepository.findByIdWithCategories(id)
                .orElseThrow(() -> new ApiException(404, "Desconto não encontrado"));
        apply(discount, body);
        return toResponse(discount);
    }

    @Transactional
    public DiscountDtos.DiscountResponse setActive(Long id, boolean active) {
        Discount discount = discountRepository.findByIdWithCategories(id)
                .orElseThrow(() -> new ApiException(404, "Desconto não encontrado"));
        discount.setActive(active);
        return toResponse(discount);
    }

    @Transactional
    public void delete(Long id) {
        Discount discount = discountRepository.findById(id)
                .orElseThrow(() -> new ApiException(404, "Desconto não encontrado"));
        discountRepository.delete(discount);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.PublicDiscount> currentPublic() {
        LocalDate today = LocalDate.now(clock.withZone(zoneId));
        return discountRepository.findActiveWithCategories().stream()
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
        return DiscountCalculator.choose(discountRepository.findActiveWithCategories(), lines, today);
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
        Set<Category> categories = resolveCategories(body.scope(), body.categoryIds());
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

    private Set<Category> resolveCategories(DiscountScope scope, List<Long> categoryIds) {
        if (scope != DiscountScope.CATEGORY) {
            return new LinkedHashSet<>();
        }
        if (categoryIds == null || categoryIds.isEmpty()) {
            throw new ApiException(400, "Selecione a categoria que receberá o desconto");
        }
        Set<Category> categories = new LinkedHashSet<>();
        for (Long categoryId : new LinkedHashSet<>(categoryIds)) {
            if (categoryId == null) {
                throw new ApiException(400, "Categoria inválida");
            }
            categories.add(categoryRepository.findById(categoryId)
                    .orElseThrow(() -> new ApiException(400, "Categoria não encontrada")));
        }
        return categories;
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
