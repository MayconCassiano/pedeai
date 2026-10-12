package com.hamburgueria.domain;

import java.io.Serializable;
import java.util.Objects;

public class OrderIdempotencyKeyId implements Serializable {

    private Long storeId;
    private String idempotencyKey;

    public OrderIdempotencyKeyId() {
    }

    public OrderIdempotencyKeyId(Long storeId, String idempotencyKey) {
        this.storeId = storeId;
        this.idempotencyKey = idempotencyKey;
    }

    public Long getStoreId() {
        return storeId;
    }

    public void setStoreId(Long storeId) {
        this.storeId = storeId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderIdempotencyKeyId that)) {
            return false;
        }
        return Objects.equals(storeId, that.storeId) && Objects.equals(idempotencyKey, that.idempotencyKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(storeId, idempotencyKey);
    }
}
