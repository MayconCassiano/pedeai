package com.hamburgueria.web.dto;

import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public class PublicOrderResponse {
    private String orderCode;
    private LocalDate orderDate;
    private OrderStatus status;
    private BigDecimal subtotal;
    private String discountName;
    private BigDecimal discountAmount;
    private BigDecimal deliveryFee;
    private BigDecimal total;
    private String whatsappUrl;
    private String message;

    public static PublicOrderResponse from(Order order) {
        PublicOrderResponse r = new PublicOrderResponse();
        r.orderCode = order.getPublicCode();
        r.orderDate = order.getOrderDate();
        r.status = order.getStatus();
        r.subtotal = order.getSubtotal();
        r.discountName = order.getDiscountName();
        r.discountAmount = order.getDiscountAmount();
        r.deliveryFee = order.getDeliveryFee();
        r.total = order.getTotal();
        r.whatsappUrl = order.getWhatsappUrl();
        r.message = order.getWhatsappMessage();
        return r;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public String getDiscountName() {
        return discountName;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public String getWhatsappUrl() {
        return whatsappUrl;
    }

    public String getMessage() {
        return message;
    }
}
