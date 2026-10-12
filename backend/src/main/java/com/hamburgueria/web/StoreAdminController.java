package com.hamburgueria.web;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderStatus;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.security.StorePrincipal;
import com.hamburgueria.service.CatalogAdminService;
import com.hamburgueria.service.DateRange;
import com.hamburgueria.service.DiscountService;
import com.hamburgueria.service.ImageStorageService;
import com.hamburgueria.service.OrderQueryService;
import com.hamburgueria.service.OrderService;
import com.hamburgueria.service.PoiOrderReportWriter;
import com.hamburgueria.service.SalesDashboardService;
import com.hamburgueria.service.SalesHistoryService;
import com.hamburgueria.service.StoreResolver;
import com.hamburgueria.service.StoreSettingsService;
import com.hamburgueria.web.dto.CatalogDtos;
import com.hamburgueria.web.dto.DiscountDtos;
import com.hamburgueria.web.dto.SalesDtos;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Store operator API. Membership is loaded from {@code store_memberships} during authentication.
 * {@code ADMIN} and {@code PLATFORM_ADMIN} are not granted this surface.
 * Dashboard, sales history and the platform account stay on the unscoped admin API.
 */
@RestController
@RequestMapping("/api/admin/stores/{slug}")
public class StoreAdminController {

    private final StoreResolver storeResolver;
    private final CatalogAdminService catalogAdminService;
    private final StoreSettingsService storeSettingsService;
    private final OrderService orderService;
    private final OrderQueryService orderQueryService;
    private final ImageStorageService imageStorageService;
    private final DiscountService discountService;
    private final SalesDashboardService salesDashboardService;
    private final SalesHistoryService salesHistoryService;
    private final AdminViews adminViews;

    public StoreAdminController(
            StoreResolver storeResolver,
            CatalogAdminService catalogAdminService,
            StoreSettingsService storeSettingsService,
            OrderService orderService,
            OrderQueryService orderQueryService,
            ImageStorageService imageStorageService,
            DiscountService discountService,
            SalesDashboardService salesDashboardService,
            SalesHistoryService salesHistoryService,
            AdminViews adminViews) {
        this.storeResolver = storeResolver;
        this.catalogAdminService = catalogAdminService;
        this.storeSettingsService = storeSettingsService;
        this.orderService = orderService;
        this.orderQueryService = orderQueryService;
        this.imageStorageService = imageStorageService;
        this.discountService = discountService;
        this.salesDashboardService = salesDashboardService;
        this.salesHistoryService = salesHistoryService;
        this.adminViews = adminViews;
    }

    @GetMapping("/categories")
    public List<Category> categories(@PathVariable String slug) {
        return catalogAdminService.categories(store(slug));
    }

    @PostMapping("/categories")
    public Category createCategory(@PathVariable String slug, @RequestBody CatalogDtos.CategoryBody body) {
        return catalogAdminService.createCategory(store(slug), body.name(), body.sortOrder(), body.active());
    }

    @PutMapping("/categories/{id}")
    public Category updateCategory(
            @PathVariable String slug, @PathVariable Long id, @RequestBody CatalogDtos.CategoryBody body) {
        return catalogAdminService.updateCategory(store(slug), id, body.name(), body.sortOrder(), body.active());
    }

    @DeleteMapping("/categories/{id}")
    public void deleteCategory(@PathVariable String slug, @PathVariable Long id) {
        catalogAdminService.deleteCategory(store(slug), id);
    }

    @GetMapping("/products")
    public List<Map<String, Object>> products(@PathVariable String slug) {
        Store store = store(slug);
        List<Product> products = catalogAdminService.products(store);
        Map<Long, List<Long>> extraIds = catalogAdminService.extraIdsByProductIds(
                products.stream().map(Product::getId).toList());
        return products.stream()
                .map(product -> adminViews.productMap(product, extraIds.getOrDefault(product.getId(), List.of())))
                .toList();
    }

    @PostMapping("/products")
    public Map<String, Object> createProduct(@PathVariable String slug, @RequestBody CatalogDtos.ProductBody body) {
        Store store = store(slug);
        Product product = catalogAdminService.createProduct(
                store, body.categoryId(), body.name(), body.description(), body.price(), body.sortOrder());
        if (body.extraIds() != null) {
            catalogAdminService.setProductExtras(store, product.getId(), body.extraIds());
        }
        return adminViews.productMap(product);
    }

    @PutMapping("/products/{id}")
    public Map<String, Object> updateProduct(
            @PathVariable String slug, @PathVariable Long id, @RequestBody CatalogDtos.ProductBody body) {
        Store store = store(slug);
        Product product = catalogAdminService.updateProduct(
                store, id, body.categoryId(), body.name(), body.description(), body.price(), body.sortOrder());
        if (body.extraIds() != null) {
            catalogAdminService.setProductExtras(store, id, body.extraIds());
        }
        return adminViews.productMap(product);
    }

    @PatchMapping("/products/{id}")
    public Map<String, Object> patchProduct(
            @PathVariable String slug, @PathVariable Long id, @RequestBody CatalogDtos.AvailabilityPatch body) {
        if (body.available() == null) {
            throw new ApiException(400, "Informe a disponibilidade");
        }
        return adminViews.productMap(catalogAdminService.setAvailable(store(slug), id, body.available()));
    }

    @PostMapping("/products/{id}/image")
    public Map<String, Object> uploadImage(
            @PathVariable String slug, @PathVariable Long id, @RequestParam("file") MultipartFile file) {
        Store store = store(slug);
        Product current = catalogAdminService.getProduct(store, id);
        String storedPath = imageStorageService.storeForStore(store.getId(), file);
        catalogAdminService.setImage(store, id, storedPath);
        if (current.getImagePath() != null && !current.getImagePath().equals(storedPath)) {
            imageStorageService.deleteIfOwned(store.getId(), current.getImagePath());
        }
        return adminViews.productMap(catalogAdminService.getProduct(store, id));
    }

    @DeleteMapping("/products/{id}")
    public void deleteProduct(@PathVariable String slug, @PathVariable Long id) {
        Store store = store(slug);
        Product product = catalogAdminService.getProduct(store, id);
        catalogAdminService.deleteProduct(store, id);
        imageStorageService.deleteIfOwned(store.getId(), product.getImagePath());
    }

    @GetMapping("/extras")
    public List<Extra> extras(@PathVariable String slug) {
        return catalogAdminService.extras(store(slug));
    }

    @PostMapping("/extras")
    public Extra createExtra(@PathVariable String slug, @RequestBody CatalogDtos.ExtraBody body) {
        return catalogAdminService.createExtra(
                store(slug), body.name(), body.price(), body.available(), body.active(), body.categoryId());
    }

    @PutMapping("/extras/{id}")
    public Extra updateExtra(
            @PathVariable String slug, @PathVariable Long id, @RequestBody CatalogDtos.ExtraBody body) {
        return catalogAdminService.updateExtra(
                store(slug), id, body.name(), body.price(), body.available(), body.active(), body.categoryId());
    }

    @DeleteMapping("/extras/{id}")
    public void deleteExtra(@PathVariable String slug, @PathVariable Long id) {
        catalogAdminService.deleteExtra(store(slug), id);
    }

    @GetMapping("/discounts")
    public List<DiscountDtos.DiscountResponse> discounts(@PathVariable String slug) {
        return discountService.list(store(slug));
    }

    @PostMapping("/discounts")
    public DiscountDtos.DiscountResponse createDiscount(
            @PathVariable String slug, @jakarta.validation.Valid @RequestBody DiscountDtos.DiscountBody body) {
        return discountService.create(store(slug), body);
    }

    @PutMapping("/discounts/{id}")
    public DiscountDtos.DiscountResponse updateDiscount(
            @PathVariable String slug,
            @PathVariable Long id,
            @jakarta.validation.Valid @RequestBody DiscountDtos.DiscountBody body) {
        return discountService.update(store(slug), id, body);
    }

    @PatchMapping("/discounts/{id}/active")
    public DiscountDtos.DiscountResponse patchDiscountActive(
            @PathVariable String slug,
            @PathVariable Long id,
            @jakarta.validation.Valid @RequestBody DiscountDtos.ActivePatch body) {
        return discountService.setActive(store(slug), id, body.active());
    }

    @DeleteMapping("/discounts/{id}")
    public void deleteDiscount(@PathVariable String slug, @PathVariable Long id) {
        discountService.delete(store(slug), id);
    }

    @GetMapping("/settings")
    public StoreSettings settings(@PathVariable String slug) {
        Store store = store(slug);
        return storeSettingsService.getForStore(store.getId());
    }

    @PutMapping("/settings")
    public StoreSettings updateSettings(
            @PathVariable String slug, @jakarta.validation.Valid @RequestBody CatalogDtos.SettingsBody body) {
        return storeSettingsService.update(
                store(slug),
                body.name(),
                body.whatsappE164(),
                body.address(),
                body.deliveryEnabled(),
                body.pickupEnabled(),
                body.deliveryFee(),
                body.minOrderAmount(),
                body.hoursText(),
                body.instagramUrl());
    }

    @PatchMapping("/settings/open")
    public StoreSettings setStoreOpen(@PathVariable String slug, @RequestBody CatalogDtos.OpenPatch body) {
        if (body == null || body.open() == null) {
            throw new ApiException(400, "Informe o status da loja");
        }
        return storeSettingsService.setOpen(store(slug), body.open());
    }

    @GetMapping("/orders")
    public List<Map<String, Object>> orders(
            @PathVariable String slug,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String fulfillmentType,
            @RequestParam(required = false) Boolean paymentPaid) {
        Store store = store(slug);
        boolean filtered = notBlank(from)
                || notBlank(to)
                || notBlank(status)
                || notBlank(fulfillmentType)
                || paymentPaid != null;
        List<Order> orders = filtered
                ? orderQueryService.search(store, from, to, status, fulfillmentType, paymentPaid)
                : orderService.list(store);
        return orders.stream().map(adminViews::orderSummary).toList();
    }

    @GetMapping("/orders/{id}")
    public Map<String, Object> order(@PathVariable String slug, @PathVariable Long id) {
        return adminViews.orderDetail(orderService.getById(store(slug), id));
    }

    @PatchMapping("/orders/{id}/status")
    public Map<String, Object> patchStatus(
            @PathVariable String slug, @PathVariable Long id, @RequestBody CatalogDtos.StatusPatch body) {
        OrderStatus status = OrderStatus.valueOf(body.status());
        return adminViews.orderDetail(orderService.updateStatus(store(slug), id, status));
    }

    @PatchMapping("/orders/{id}/payment")
    public Map<String, Object> patchPayment(
            @PathVariable String slug,
            @PathVariable Long id,
            @jakarta.validation.Valid @RequestBody CatalogDtos.PaymentPatch body) {
        return adminViews.orderDetail(orderService.updatePaymentPaid(store(slug), id, body.paid()));
    }

    @GetMapping("/dashboard")
    public SalesDtos.SalesDashboard dashboard(
            @PathVariable String slug, @RequestParam String from, @RequestParam String to) {
        return salesDashboardService.dashboard(store(slug), DateRange.parse(from, to));
    }

    @GetMapping("/history/preview")
    public SalesDtos.HistoryPreview historyPreview(
            @PathVariable String slug, @RequestParam String from, @RequestParam String to) {
        return salesHistoryService.preview(store(slug), DateRange.parse(from, to));
    }

    @GetMapping("/history/export")
    public ResponseEntity<byte[]> historyExport(
            @PathVariable String slug, @RequestParam String from, @RequestParam String to) {
        Store store = store(slug);
        DateRange period = DateRange.parse(from, to);
        byte[] xlsx = salesHistoryService.export(store, period);
        if (!PoiOrderReportWriter.isXlsx(xlsx)) {
            throw new ApiException(500, "Não foi possível gerar o relatório XLSX. Nenhum pedido foi excluído.");
        }
        String filename = "historico-pedidos-" + period.from() + "-" + period.to() + ".xlsx";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .contentLength(xlsx.length)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(xlsx);
    }

    @DeleteMapping("/history")
    public SalesDtos.HistoryDeleted historyClear(
            @PathVariable String slug,
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(defaultValue = "false") boolean confirm) {
        return salesHistoryService.clear(store(slug), DateRange.parse(from, to), confirm);
    }

    private Store store(String slug) {
        return storeResolver.requireMember(slug, requireStoreAdmin());
    }

    private static StorePrincipal requireStoreAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getDetails() instanceof StorePrincipal principal)) {
            throw new ApiException(401, "Não autenticado");
        }
        if (principal.role() != Role.STORE_ADMIN) {
            throw new ApiException(403, "Acesso negado");
        }
        return principal;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
