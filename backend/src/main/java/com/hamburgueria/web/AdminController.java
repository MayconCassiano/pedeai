package com.hamburgueria.web;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.OrderItemExtra;
import com.hamburgueria.domain.OrderStatus;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.service.CatalogAdminService;
import com.hamburgueria.service.DiscountService;
import com.hamburgueria.service.ImageStorageService;
import com.hamburgueria.service.OrderQueryService;
import com.hamburgueria.service.OrderService;
import com.hamburgueria.service.StoreSettingsService;
import com.hamburgueria.web.dto.CatalogDtos;
import com.hamburgueria.web.dto.DiscountDtos;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final CatalogAdminService catalogAdminService;
    private final StoreSettingsService storeSettingsService;
    private final OrderService orderService;
    private final OrderQueryService orderQueryService;
    private final ImageStorageService imageStorageService;
    private final DiscountService discountService;

    public AdminController(
            CatalogAdminService catalogAdminService,
            StoreSettingsService storeSettingsService,
            OrderService orderService,
            OrderQueryService orderQueryService,
            ImageStorageService imageStorageService,
            DiscountService discountService) {
        this.catalogAdminService = catalogAdminService;
        this.storeSettingsService = storeSettingsService;
        this.orderService = orderService;
        this.orderQueryService = orderQueryService;
        this.imageStorageService = imageStorageService;
        this.discountService = discountService;
    }

    @GetMapping("/categories")
    public List<Category> categories() {
        return catalogAdminService.categories();
    }

    @PostMapping("/categories")
    public Category createCategory(@RequestBody CatalogDtos.CategoryBody body) {
        return catalogAdminService.createCategory(body.name(), body.sortOrder(), body.active());
    }

    @PutMapping("/categories/{id}")
    public Category updateCategory(@PathVariable Long id, @RequestBody CatalogDtos.CategoryBody body) {
        return catalogAdminService.updateCategory(id, body.name(), body.sortOrder(), body.active());
    }

    @DeleteMapping("/categories/{id}")
    public void deleteCategory(@PathVariable Long id) {
        catalogAdminService.deleteCategory(id);
    }

    @GetMapping("/products")
    public List<Map<String, Object>> products() {
        List<Product> products = catalogAdminService.products();
        Map<Long, List<Long>> extraIds = catalogAdminService.extraIdsByProductIds(
                products.stream().map(Product::getId).toList());
        return products.stream()
                .map(product -> productMap(product, extraIds.getOrDefault(product.getId(), List.of())))
                .toList();
    }

    @PostMapping("/products")
    public Map<String, Object> createProduct(@RequestBody CatalogDtos.ProductBody body) {
        Product p = catalogAdminService.createProduct(
                body.categoryId(),
                body.name(),
                body.description(),
                body.price(),
                body.sortOrder());
        if (body.extraIds() != null) {
            catalogAdminService.setProductExtras(p.getId(), body.extraIds());
        }
        return productMap(p);
    }

    @PutMapping("/products/{id}")
    public Map<String, Object> updateProduct(@PathVariable Long id, @RequestBody CatalogDtos.ProductBody body) {
        Product p = catalogAdminService.updateProduct(
                id,
                body.categoryId(),
                body.name(),
                body.description(),
                body.price(),
                body.sortOrder());
        if (body.extraIds() != null) {
            catalogAdminService.setProductExtras(id, body.extraIds());
        }
        return productMap(p);
    }

    @PatchMapping("/products/{id}")
    public Map<String, Object> patchProduct(@PathVariable Long id, @RequestBody CatalogDtos.AvailabilityPatch body) {
        if (body.available() == null) {
            throw new ApiException(400, "Informe a disponibilidade");
        }
        return productMap(catalogAdminService.setAvailable(id, body.available()));
    }

    @PostMapping("/products/{id}/image")
    public Map<String, Object> uploadImage(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        catalogAdminService.getProduct(id);
        String storedPath = imageStorageService.store(file);
        catalogAdminService.setImage(id, storedPath);
        return productMap(catalogAdminService.getProduct(id));
    }

    @DeleteMapping("/products/{id}")
    public void deleteProduct(@PathVariable Long id) {
        catalogAdminService.deleteProduct(id);
    }

    @GetMapping("/extras")
    public List<Extra> extras() {
        return catalogAdminService.extras();
    }

    @PostMapping("/extras")
    public Extra createExtra(@RequestBody CatalogDtos.ExtraBody body) {
        return catalogAdminService.createExtra(body.name(), body.price(), body.available(), body.active(), body.categoryId());
    }

    @PutMapping("/extras/{id}")
    public Extra updateExtra(@PathVariable Long id, @RequestBody CatalogDtos.ExtraBody body) {
        return catalogAdminService.updateExtra(id, body.name(), body.price(), body.available(), body.active(), body.categoryId());
    }

    @DeleteMapping("/extras/{id}")
    public void deleteExtra(@PathVariable Long id) {
        catalogAdminService.deleteExtra(id);
    }

    @GetMapping("/discounts")
    public List<DiscountDtos.DiscountResponse> discounts() {
        return discountService.list();
    }

    @PostMapping("/discounts")
    public DiscountDtos.DiscountResponse createDiscount(
            @jakarta.validation.Valid @RequestBody DiscountDtos.DiscountBody body) {
        return discountService.create(body);
    }

    @PutMapping("/discounts/{id}")
    public DiscountDtos.DiscountResponse updateDiscount(
            @PathVariable Long id, @jakarta.validation.Valid @RequestBody DiscountDtos.DiscountBody body) {
        return discountService.update(id, body);
    }

    @PatchMapping("/discounts/{id}/active")
    public DiscountDtos.DiscountResponse patchDiscountActive(
            @PathVariable Long id, @jakarta.validation.Valid @RequestBody DiscountDtos.ActivePatch body) {
        return discountService.setActive(id, body.active());
    }

    @DeleteMapping("/discounts/{id}")
    public void deleteDiscount(@PathVariable Long id) {
        discountService.delete(id);
    }

    @GetMapping("/settings")
    public StoreSettings settings() {
        return storeSettingsService.get();
    }

    @PutMapping("/settings")
    public StoreSettings updateSettings(@jakarta.validation.Valid @RequestBody CatalogDtos.SettingsBody body) {
        return storeSettingsService.update(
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
    public StoreSettings setStoreOpen(@RequestBody CatalogDtos.OpenPatch body) {
        if (body == null || body.open() == null) {
            throw new ApiException(400, "Informe o status da loja");
        }
        return storeSettingsService.setOpen(body.open());
    }

    @GetMapping("/orders")
    public List<Map<String, Object>> orders(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String fulfillmentType,
            @RequestParam(required = false) Boolean paymentPaid) {
        boolean filtered = notBlank(from)
                || notBlank(to)
                || notBlank(status)
                || notBlank(fulfillmentType)
                || paymentPaid != null;
        List<Order> orders = filtered
                ? orderQueryService.search(from, to, status, fulfillmentType, paymentPaid)
                : orderService.list();
        return orders.stream().map(this::orderSummary).toList();
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    @GetMapping("/orders/{id}")
    public Map<String, Object> order(@PathVariable Long id) {
        return orderDetail(orderService.getById(id));
    }

    @PatchMapping("/orders/{id}/status")
    public Map<String, Object> patchStatus(@PathVariable Long id, @RequestBody CatalogDtos.StatusPatch body) {
        OrderStatus status = OrderStatus.valueOf(body.status());
        return orderDetail(orderService.updateStatus(id, status));
    }

    @PatchMapping("/orders/{id}/payment")
    public Map<String, Object> patchPayment(
            @PathVariable Long id, @jakarta.validation.Valid @RequestBody CatalogDtos.PaymentPatch body) {
        return orderDetail(orderService.updatePaymentPaid(id, body.paid()));
    }

    private Map<String, Object> productMap(Product p) {
        return productMap(p, catalogAdminService.extraIdsForProduct(p.getId()));
    }

    private Map<String, Object> productMap(Product p, List<Long> extraIds) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", p.getId());
        map.put("categoryId", p.getCategory().getId());
        map.put("name", p.getName());
        map.put("description", p.getDescription());
        map.put("price", p.getPrice());
        map.put("imagePath", p.getImagePath());
        map.put("imageUrl", imageStorageService.toPublicUrl(p.getImagePath()));
        map.put("available", p.isAvailable());
        map.put("sortOrder", p.getSortOrder());
        map.put("extraIds", extraIds);
        return map;
    }

    private Map<String, Object> orderSummary(Order o) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", o.getId());
        map.put("publicCode", o.getPublicCode());
        map.put("orderDate", o.getOrderDate());
        map.put("status", o.getStatus());
        map.put("fulfillmentType", o.getFulfillmentType());
        map.put("customerName", o.getCustomerName());
        map.put("total", o.getTotal());
        map.put("paymentMethod", o.getPaymentMethod());
        map.put("paymentPaid", o.isPaymentPaid());
        map.put("createdAt", o.getCreatedAt());
        return map;
    }

    private Map<String, Object> orderDetail(Order o) {
        Map<String, Object> map = orderSummary(o);
        map.put("customerPhone", o.getCustomerPhone());
        map.put("addressStreet", o.getAddressStreet());
        map.put("addressNumber", o.getAddressNumber());
        map.put("addressComplement", o.getAddressComplement());
        map.put("addressNeighborhood", o.getAddressNeighborhood());
        map.put("addressCity", o.getAddressCity());
        map.put("subtotal", o.getSubtotal());
        map.put("discountName", o.getDiscountName());
        map.put("discountAmount", o.getDiscountAmount());
        map.put("deliveryFee", o.getDeliveryFee());
        map.put("whatsappUrl", o.getWhatsappUrl());
        map.put("whatsappMessage", o.getWhatsappMessage());
        map.put("pickup", o.getFulfillmentType() == FulfillmentType.PICKUP);
        map.put("items", o.getItems().stream().map(this::itemMap).toList());
        return map;
    }

    private Map<String, Object> itemMap(OrderItem item) {
        Map<String, Object> map = new HashMap<>();
        map.put("productName", item.getProductName());
        map.put("unitPrice", item.getUnitPrice());
        map.put("quantity", item.getQuantity());
        map.put("notes", item.getNotes());
        map.put("extras", item.getExtras().stream().map(this::extraMap).toList());
        return map;
    }

    private Map<String, Object> extraMap(OrderItemExtra extra) {
        Map<String, Object> map = new HashMap<>();
        map.put("name", extra.getExtraName());
        map.put("unitPrice", extra.getUnitPrice());
        map.put("quantity", extra.getQuantity());
        return map;
    }
}
