package com.hamburgueria.web;

import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.service.ImageStorageService;
import com.hamburgueria.service.OrderService;
import com.hamburgueria.service.PublicCatalogService;
import com.hamburgueria.service.StoreSettingsService;
import com.hamburgueria.web.dto.CatalogDtos;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import com.hamburgueria.web.dto.PublicOrderPreviewRequest;
import com.hamburgueria.web.dto.PublicOrderPreviewResponse;
import com.hamburgueria.web.dto.PublicOrderResponse;
import com.hamburgueria.service.ImageStorageService.PublicImage;
import jakarta.validation.Valid;
import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpHeaders;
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
    private final PublicCatalogService publicCatalogService;
    private final OrderService orderService;
    private final ImageStorageService imageStorageService;

    public PublicController(
            StoreSettingsService storeSettingsService,
            PublicCatalogService publicCatalogService,
            OrderService orderService,
            ImageStorageService imageStorageService) {
        this.storeSettingsService = storeSettingsService;
        this.publicCatalogService = publicCatalogService;
        this.orderService = orderService;
        this.imageStorageService = imageStorageService;
    }

    @GetMapping("/store")
    public ResponseEntity<CatalogDtos.PublicStore> store() {
        long started = System.nanoTime();
        StoreSettings s = storeSettingsService.get();
        CatalogDtos.PublicStore body = new CatalogDtos.PublicStore(
                s.getName(),
                s.getAddress(),
                s.isDeliveryEnabled(),
                s.isPickupEnabled(),
                s.getDeliveryFee(),
                s.getMinOrderAmount(),
                s.getHoursText(),
                s.getInstagramUrl(),
                s.isOpen());
        return ResponseEntity.ok()
                .header("Server-Timing", appTiming(started))
                .body(body);
    }

    @GetMapping("/catalog")
    public ResponseEntity<CatalogDtos.PublicCatalog> catalog() {
        long started = System.nanoTime();
        CatalogDtos.PublicCatalog body = publicCatalogService.catalog();
        return ResponseEntity.ok()
                .header("Server-Timing", appTiming(started))
                .body(body);
    }

    private static String appTiming(long startedNanos) {
        return "app;dur=" + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
    }

    @PostMapping("/order-preview")
    public PublicOrderPreviewResponse previewOrder(@Valid @RequestBody PublicOrderPreviewRequest request) {
        return orderService.preview(request);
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

    @GetMapping("/images/stores/{storeId}/products/{filename}")
    public ResponseEntity<byte[]> storeImage(@PathVariable long storeId, @PathVariable String filename) {
        PublicImage image = imageStorageService.loadStoreProduct(storeId, filename);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, image.contentType())
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
                .body(image.bytes());
    }

    @GetMapping("/images/{filename}")
    public ResponseEntity<byte[]> image(@PathVariable String filename) {
        PublicImage image = imageStorageService.loadPublic(filename);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, image.contentType())
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
                .body(image.bytes());
    }
}
