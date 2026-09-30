package com.hamburgueria.web.dto;

import java.math.BigDecimal;

public class PublicOrderPreviewResponse {
    private BigDecimal subtotal;
    private String discountName;
    private BigDecimal discountAmount;
    private BigDecimal deliveryFee;
    private BigDecimal total;

    public PublicOrderPreviewResponse(
            BigDecimal subtotal,
            String discountName,
            BigDecimal discountAmount,
            BigDecimal deliveryFee,
            BigDecimal total) {
        this.subtotal = subtotal;
        this.discountName = discountName;
        this.discountAmount = discountAmount;
        this.deliveryFee = deliveryFee;
        this.total = total;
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
}
