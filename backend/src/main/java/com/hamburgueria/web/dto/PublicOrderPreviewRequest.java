package com.hamburgueria.web.dto;

import com.hamburgueria.domain.FulfillmentType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;

public class PublicOrderPreviewRequest {

    @NotEmpty
    @Valid
    private List<PublicCreateOrderRequest.Item> items = new ArrayList<>();

    @NotNull
    private FulfillmentType fulfillmentType;

    public List<PublicCreateOrderRequest.Item> getItems() {
        return items;
    }

    public void setItems(List<PublicCreateOrderRequest.Item> items) {
        this.items = items;
    }

    public FulfillmentType getFulfillmentType() {
        return fulfillmentType;
    }

    public void setFulfillmentType(FulfillmentType fulfillmentType) {
        this.fulfillmentType = fulfillmentType;
    }
}
