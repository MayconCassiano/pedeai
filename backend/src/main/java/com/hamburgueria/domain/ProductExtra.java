package com.hamburgueria.domain;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_extras")
public class ProductExtra {

    @EmbeddedId
    private ProductExtraId id = new ProductExtraId();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("productId")
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("extraId")
    @JoinColumn(name = "extra_id")
    private Extra extra;

    public ProductExtra() {
    }

    public ProductExtra(Product product, Extra extra) {
        this.product = product;
        this.extra = extra;
        this.id = new ProductExtraId(product.getId(), extra.getId());
    }

    public ProductExtraId getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public Extra getExtra() {
        return extra;
    }
}
