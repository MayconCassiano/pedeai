package com.hamburgueria.web.dto;

import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

public class PublicCreateOrderRequest {

    @NotEmpty
    @Valid
    private List<Item> items = new ArrayList<>();

    @NotBlank
    private String customerName;

    @NotBlank
    @Size(max = 32)
    @Pattern(regexp = "\\d{1,32}", message = "Telefone inválido. Use apenas números.")
    private String customerPhone;

    @NotNull
    private FulfillmentType fulfillmentType;

    @Valid
    private Address address;

    @NotNull
    private PaymentMethod paymentMethod;

    public List<Item> getItems() {
        return items;
    }

    public void setItems(List<Item> items) {
        this.items = items;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public FulfillmentType getFulfillmentType() {
        return fulfillmentType;
    }

    public void setFulfillmentType(FulfillmentType fulfillmentType) {
        this.fulfillmentType = fulfillmentType;
    }

    public Address getAddress() {
        return address;
    }

    public void setAddress(Address address) {
        this.address = address;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public static class Item {
        @NotNull
        private Long productId;

        @Min(1)
        private int quantity;

        private String notes;

        @Valid
        private List<ExtraQty> extras = new ArrayList<>();

        public Long getProductId() {
            return productId;
        }

        public void setProductId(Long productId) {
            this.productId = productId;
        }

        public int getQuantity() {
            return quantity;
        }

        public void setQuantity(int quantity) {
            this.quantity = quantity;
        }

        public String getNotes() {
            return notes;
        }

        public void setNotes(String notes) {
            this.notes = notes;
        }

        public List<ExtraQty> getExtras() {
            return extras;
        }

        public void setExtras(List<ExtraQty> extras) {
            this.extras = extras;
        }
    }

    public static class ExtraQty {
        @NotNull
        private Long extraId;

        @Min(1)
        private int quantity;

        public Long getExtraId() {
            return extraId;
        }

        public void setExtraId(Long extraId) {
            this.extraId = extraId;
        }

        public int getQuantity() {
            return quantity;
        }

        public void setQuantity(int quantity) {
            this.quantity = quantity;
        }
    }

    public static class Address {
        private String street;
        private String number;
        private String complement;
        private String neighborhood;
        private String city;

        public String getStreet() {
            return street;
        }

        public void setStreet(String street) {
            this.street = street;
        }

        public String getNumber() {
            return number;
        }

        public void setNumber(String number) {
            this.number = number;
        }

        public String getComplement() {
            return complement;
        }

        public void setComplement(String complement) {
            this.complement = complement;
        }

        public String getNeighborhood() {
            return neighborhood;
        }

        public void setNeighborhood(String neighborhood) {
            this.neighborhood = neighborhood;
        }

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }
    }
}
