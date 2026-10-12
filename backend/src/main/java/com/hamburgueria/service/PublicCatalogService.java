package com.hamburgueria.service;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.ProductExtra;
import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.CategoryRepository;
import com.hamburgueria.repository.ExtraRepository;
import com.hamburgueria.repository.ProductExtraRepository;
import com.hamburgueria.repository.ProductRepository;
import com.hamburgueria.web.dto.CatalogDtos;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicCatalogService {

    private static final Logger log = LoggerFactory.getLogger(PublicCatalogService.class);

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ExtraRepository extraRepository;
    private final ProductExtraRepository productExtraRepository;
    private final DiscountService discountService;
    private final ImageStorageService imageStorageService;
    private final StoreContext storeContext;

    public PublicCatalogService(
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            ExtraRepository extraRepository,
            ProductExtraRepository productExtraRepository,
            DiscountService discountService,
            ImageStorageService imageStorageService,
            StoreContext storeContext) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.extraRepository = extraRepository;
        this.productExtraRepository = productExtraRepository;
        this.discountService = discountService;
        this.imageStorageService = imageStorageService;
        this.storeContext = storeContext;
    }

    @Transactional(readOnly = true)
    public CatalogDtos.PublicCatalog catalog() {
        return catalog(storeContext.requireLegacyStore());
    }

    @Transactional(readOnly = true)
    public CatalogDtos.PublicCatalog catalog(Store store) {
        long started = System.nanoTime();
        Long storeId = store.getId();
        List<Category> categories = categoryRepository.findByStore_IdAndActiveTrueOrderBySortOrderAscIdAsc(storeId);
        long afterCategories = System.nanoTime();

        List<Long> categoryIds = categories.stream().map(Category::getId).toList();
        List<Product> products = categoryIds.isEmpty()
                ? List.of()
                : productRepository.findByCategoryIdInOrderBySortOrderAscIdAsc(categoryIds);
        long afterProducts = System.nanoTime();

        List<Extra> extras = extraRepository.findAllWithCategoryByStoreId(storeId);
        long afterExtras = System.nanoTime();

        Map<Long, List<Extra>> linkedByProduct = loadLinkedExtras(products);
        long afterLinks = System.nanoTime();

        List<CatalogDtos.PublicExtra> extraDtos = extras.stream()
                .filter(extra -> extra.isActive() && extra.isAvailable())
                .map(extra -> new CatalogDtos.PublicExtra(extra.getId(), extra.getName(), extra.getPrice()))
                .toList();

        Map<Long, List<Product>> productsByCategory = new LinkedHashMap<>();
        for (Product product : products) {
            productsByCategory
                    .computeIfAbsent(product.getCategory().getId(), id -> new ArrayList<>())
                    .add(product);
        }

        List<CatalogDtos.PublicCategory> categoryDtos = new ArrayList<>();
        for (Category category : categories) {
            List<CatalogDtos.PublicProduct> productDtos = new ArrayList<>();
            for (Product product : productsByCategory.getOrDefault(category.getId(), List.of())) {
                List<CatalogDtos.PublicExtra> productExtras = CatalogExtrasResolver
                        .extrasForProduct(
                                product,
                                extras,
                                linkedByProduct.getOrDefault(product.getId(), List.of()))
                        .stream()
                        .map(extra -> new CatalogDtos.PublicExtra(extra.getId(), extra.getName(), extra.getPrice()))
                        .toList();
                productDtos.add(new CatalogDtos.PublicProduct(
                        product.getId(),
                        category.getId(),
                        product.getName(),
                        product.getDescription(),
                        product.getPrice(),
                        imageStorageService.toPublicUrl(product.getImagePath()),
                        product.isAvailable(),
                        productExtras));
            }
            categoryDtos.add(new CatalogDtos.PublicCategory(category.getId(), category.getName(), productDtos));
        }

        List<CatalogDtos.PublicDiscount> discounts = discountService.currentPublic(store);
        long finished = System.nanoTime();
        log.debug(
                "public catalog timings categories={}ms products={}ms extras={}ms links={}ms discounts={}ms total={}ms products={}",
                millis(started, afterCategories),
                millis(afterCategories, afterProducts),
                millis(afterProducts, afterExtras),
                millis(afterExtras, afterLinks),
                millis(afterLinks, finished),
                millis(started, finished),
                products.size());
        return new CatalogDtos.PublicCatalog(categoryDtos, extraDtos, discounts);
    }

    private Map<Long, List<Extra>> loadLinkedExtras(List<Product> products) {
        List<Long> productIds = products.stream().map(Product::getId).toList();
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<Extra>> linkedByProduct = new HashMap<>();
        for (ProductExtra link : productExtraRepository.findByProductIdIn(productIds)) {
            linkedByProduct
                    .computeIfAbsent(link.getId().getProductId(), id -> new ArrayList<>())
                    .add(link.getExtra());
        }
        return linkedByProduct;
    }

    private static long millis(long startNanos, long endNanos) {
        return (endNanos - startNanos) / 1_000_000L;
    }
}
