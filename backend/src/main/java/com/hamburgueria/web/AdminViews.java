package com.hamburgueria.web;

import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.OrderItemExtra;
import com.hamburgueria.domain.Product;
import com.hamburgueria.service.CatalogAdminService;
import com.hamburgueria.service.ImageStorageService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class AdminViews {

    private final CatalogAdminService catalogAdminService;
    private final ImageStorageService imageStorageService;

    public AdminViews(CatalogAdminService catalogAdminService, ImageStorageService imageStorageService) {
        this.catalogAdminService = catalogAdminService;
        this.imageStorageService = imageStorageService;
    }

    public Map<String, Object> productMap(Product product) {
        return productMap(product, catalogAdminService.extraIdsForProduct(product.getId()));
    }

    public Map<String, Object> productMap(Product product, List<Long> extraIds) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", product.getId());
        map.put("categoryId", product.getCategory().getId());
        map.put("name", product.getName());
        map.put("description", product.getDescription());
        map.put("price", product.getPrice());
        map.put("imagePath", product.getImagePath());
        map.put("imageUrl", imageStorageService.toPublicUrl(product.getImagePath()));
        map.put("available", product.isAvailable());
        map.put("sortOrder", product.getSortOrder());
        map.put("extraIds", extraIds);
        return map;
    }

    public Map<String, Object> orderSummary(Order order) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", order.getId());
        map.put("publicCode", order.getPublicCode());
        map.put("orderDate", order.getOrderDate());
        map.put("status", order.getStatus());
        map.put("fulfillmentType", order.getFulfillmentType());
        map.put("customerName", order.getCustomerName());
        map.put("total", order.getTotal());
        map.put("paymentMethod", order.getPaymentMethod());
        map.put("paymentPaid", order.isPaymentPaid());
        map.put("createdAt", order.getCreatedAt());
        return map;
    }

    public Map<String, Object> orderDetail(Order order) {
        Map<String, Object> map = orderSummary(order);
        map.put("customerPhone", order.getCustomerPhone());
        map.put("addressStreet", order.getAddressStreet());
        map.put("addressNumber", order.getAddressNumber());
        map.put("addressComplement", order.getAddressComplement());
        map.put("addressNeighborhood", order.getAddressNeighborhood());
        map.put("addressCity", order.getAddressCity());
        map.put("subtotal", order.getSubtotal());
        map.put("discountName", order.getDiscountName());
        map.put("discountAmount", order.getDiscountAmount());
        map.put("deliveryFee", order.getDeliveryFee());
        map.put("whatsappUrl", order.getWhatsappUrl());
        map.put("whatsappMessage", order.getWhatsappMessage());
        map.put("pickup", order.getFulfillmentType() == FulfillmentType.PICKUP);
        map.put("items", order.getItems().stream().map(this::itemMap).toList());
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
