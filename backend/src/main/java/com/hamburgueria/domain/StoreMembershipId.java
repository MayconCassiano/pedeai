package com.hamburgueria.domain;

import java.io.Serializable;
import java.util.Objects;

public class StoreMembershipId implements Serializable {

    private Long userId;
    private Long storeId;

    public StoreMembershipId() {
    }

    public StoreMembershipId(Long userId, Long storeId) {
        this.userId = userId;
        this.storeId = storeId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getStoreId() {
        return storeId;
    }

    public void setStoreId(Long storeId) {
        this.storeId = storeId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StoreMembershipId that)) {
            return false;
        }
        return Objects.equals(userId, that.userId) && Objects.equals(storeId, that.storeId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, storeId);
    }
}
