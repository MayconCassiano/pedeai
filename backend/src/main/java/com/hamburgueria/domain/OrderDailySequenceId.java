package com.hamburgueria.domain;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

public class OrderDailySequenceId implements Serializable {

    private Long storeId;
    private LocalDate orderDate;

    public OrderDailySequenceId() {
    }

    public OrderDailySequenceId(Long storeId, LocalDate orderDate) {
        this.storeId = storeId;
        this.orderDate = orderDate;
    }

    public Long getStoreId() {
        return storeId;
    }

    public void setStoreId(Long storeId) {
        this.storeId = storeId;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDate orderDate) {
        this.orderDate = orderDate;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderDailySequenceId that)) {
            return false;
        }
        return Objects.equals(storeId, that.storeId) && Objects.equals(orderDate, that.orderDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(storeId, orderDate);
    }
}
