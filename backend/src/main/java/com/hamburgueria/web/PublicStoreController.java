package com.hamburgueria.web;

import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.service.OrderService;
import com.hamburgueria.service.PublicCatalogService;
import com.hamburgueria.service.StoreResolver;
import com.hamburgueria.service.StoreSettingsService;
import com.hamburgueria.web.dto.CatalogDtos;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import com.hamburgueria.web.dto.PublicOrderPreviewRequest;
import com.hamburgueria.web.dto.PublicOrderPreviewResponse;
import com.hamburgueria.web.dto.PublicOrderResponse;
import jakarta.validation.Valid;
import java.util.concurrent.TimeUnit;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/stores/{slug}")
public class PublicStoreController {

    private final StoreResolver storeResolver;
    private final StoreSettingsService storeSettingsService;
    private final PublicCatalogService publicCatalogService;
    private final OrderService orderService;

    public PublicStoreController(
            StoreResolver storeResolver,
            StoreSettingsService storeSettingsService,
            PublicCatalogService publicCatalogService,
            OrderService orderService) {
        this.storeResolver = storeResolver;
        this.storeSettingsService = storeSettingsService;
        this.publicCatalogService = publicCatalogService;
        this.orderService = orderService;
    }

    @GetMapping("/store")
    public ResponseEntity<CatalogDtos.PublicStore> store(@PathVariable String slug) {
        long started = System.nanoTime();
        Store store = storeResolver.requirePublic(slug);
        return ResponseEntity.ok()
                .header("Server-Timing", appTiming(started))
                .body(toPublicStore(storeSettingsService.getForStore(store.getId())));
    }

    @GetMapping("/catalog")
    public ResponseEntity<CatalogDtos.PublicCatalog> catalog(@PathVariable String slug) {
        long started = System.nanoTime();
        Store store = storeResolver.requirePublic(slug);
        return ResponseEntity.ok()
                .header("Server-Timing", appTiming(started))
                .body(publicCatalogService.catalog(store));
    }

    @PostMapping("/order-preview")
    public PublicOrderPreviewResponse previewOrder(
            @PathVariable String slug, @Valid @RequestBody PublicOrderPreviewRequest request) {
        return orderService.preview(storeResolver.requirePublic(slug), request);
    }

    @PostMapping("/orders")
    public PublicOrderResponse createOrder(
            @PathVariable String slug,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody PublicCreateOrderRequest request) {
        return orderService.createForStore(storeResolver.requirePublic(slug), idempotencyKey, request);
    }

    @GetMapping("/orders/{orderDate}/{code}")
    public PublicOrderResponse getOrder(
            @PathVariable String slug, @PathVariable String orderDate, @PathVariable String code) {
        Store store = storeResolver.requirePublic(slug);
        return PublicOrderResponse.from(
                orderService.getByPublicCodeAndDate(store, OrderService.parseOrderDate(orderDate), code));
    }

    private static CatalogDtos.PublicStore toPublicStore(StoreSettings settings) {
        return new CatalogDtos.PublicStore(
                settings.getName(),
                settings.getAddress(),
                settings.isDeliveryEnabled(),
                settings.isPickupEnabled(),
                settings.getDeliveryFee(),
                settings.getMinOrderAmount(),
                settings.getHoursText(),
                settings.getInstagramUrl(),
                settings.isOpen());
    }

    private static String appTiming(long startedNanos) {
        return "app;dur=" + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
    }
}
