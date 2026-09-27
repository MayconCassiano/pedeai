package com.hamburgueria.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ProductExtraId implements Serializable {

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "extra_id")
    private Long extraId;

    public ProductExtraId() {
    }

    public ProductExtraId(Long productId, Long extraId) {
        this.productId = productId;
        this.extraId = extraId;
    }

    public Long getProductId() {
        return productId;
    }

    public Long getExtraId() {
        return extraId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ProductExtraId that)) {
            return false;
        }
        return Objects.equals(productId, that.productId) && Objects.equals(extraId, that.extraId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(productId, extraId);
    }
}
