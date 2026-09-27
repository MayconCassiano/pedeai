package com.hamburgueria.web;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.repository.CategoryRepository;
import com.hamburgueria.repository.ExtraRepository;
import com.hamburgueria.repository.ProductExtraRepository;
import com.hamburgueria.repository.ProductRepository;
import com.hamburgueria.service.ImageStorageService;
import com.hamburgueria.service.OrderService;
import com.hamburgueria.service.StoreSettingsService;
import com.hamburgueria.web.dto.CatalogDtos;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import com.hamburgueria.web.dto.PublicOrderResponse;
import jakarta.validation.Valid;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final StoreSettingsService storeSettingsService;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ExtraRepository extraRepository;
    private final ProductExtraRepository productExtraRepository;
    private final OrderService orderService;
    private final ImageStorageService imageStorageService;

    public PublicController(
            StoreSettingsService storeSettingsService,
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            ExtraRepository extraRepository,
            ProductExtraRepository productExtraRepository,
            OrderService orderService,
            ImageStorageService imageStorageService) {
        this.storeSettingsService = storeSettingsService;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.extraRepository = extraRepository;
        this.productExtraRepository = productExtraRepository;
        this.orderService = orderService;
        this.imageStorageService = imageStorageService;
    }

    @GetMapping("/store")
    public CatalogDtos.PublicStore store() {
        StoreSettings s = storeSettingsService.get();
        return new CatalogDtos.PublicStore(
                s.getName(),
                s.getAddress(),
                s.isDeliveryEnabled(),
                s.isPickupEnabled(),
                s.getDeliveryFee(),
                s.getMinOrderAmount(),
                s.getHoursText(),
                s.getInstagramUrl());
    }

    @GetMapping("/catalog")
    public CatalogDtos.PublicCatalog catalog() {
        List<Extra> allExtras = extraRepository.findAll().stream()
                .filter(e -> e.isActive() && e.isAvailable())
                .toList();
        List<CatalogDtos.PublicExtra> extraDtos = allExtras.stream()
                .map(e -> new CatalogDtos.PublicExtra(e.getId(), e.getName(), e.getPrice()))
                .toList();
        List<CatalogDtos.PublicCategory> categories = new ArrayList<>();
        for (Category category : categoryRepository.findByActiveTrueOrderBySortOrderAscIdAsc()) {
            List<CatalogDtos.PublicProduct> products = new ArrayList<>();
            for (Product p : productRepository.findByCategoryIdOrderBySortOrderAscIdAsc(category.getId())) {
                List<CatalogDtos.PublicExtra> productExtras;
                var links = productExtraRepository.findByProductId(p.getId());
                if (links.isEmpty()) {
                    productExtras = extraDtos;
                } else {
                    productExtras = links.stream()
                            .map(ProductExtra -> ProductExtra.getExtra())
                            .filter(e -> e.isActive() && e.isAvailable())
                            .map(e -> new CatalogDtos.PublicExtra(e.getId(), e.getName(), e.getPrice()))
                            .toList();
                }
                String imageUrl = p.getImagePath() == null ? null : "/api/public/images/" + p.getImagePath();
                products.add(new CatalogDtos.PublicProduct(
                        p.getId(),
                        category.getId(),
                        p.getName(),
                        p.getDescription(),
                        p.getPrice(),
                        imageUrl,
                        p.isAvailable(),
                        productExtras));
            }
            categories.add(new CatalogDtos.PublicCategory(category.getId(), category.getName(), products));
        }
        return new CatalogDtos.PublicCatalog(categories, extraDtos);
    }

    @PostMapping("/orders")
    public PublicOrderResponse createOrder(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody PublicCreateOrderRequest request) {
        return orderService.createFromPublicRequest(idempotencyKey, request);
    }

    @GetMapping("/orders/{orderDate}/{code}")
    public PublicOrderResponse getOrder(@PathVariable String orderDate, @PathVariable String code) {
        return PublicOrderResponse.from(
                orderService.getByPublicCodeAndDate(OrderService.parseOrderDate(orderDate), code));
    }

    @GetMapping("/images/{filename}")
    public ResponseEntity<Resource> image(@PathVariable String filename) {
        Path path = imageStorageService.resolve(filename);
        String contentType = filename.endsWith(".png")
                ? MediaType.IMAGE_PNG_VALUE
                : filename.endsWith(".webp") ? "image/webp" : MediaType.IMAGE_JPEG_VALUE;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .body(new FileSystemResource(path));
    }
}
