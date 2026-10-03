package com.hamburgueria.web.dto;

import java.math.BigDecimal;
import java.util.List;

public class CatalogDtos {

    public record PublicStore(
            String name,
            String address,
            boolean deliveryEnabled,
            boolean pickupEnabled,
            BigDecimal deliveryFee,
            BigDecimal minOrderAmount,
            String hoursText,
            String instagramUrl,
            boolean open) {}

    public record PublicExtra(Long id, String name, BigDecimal price) {}

    public record PublicProduct(
            Long id,
            Long categoryId,
            String name,
            String description,
            BigDecimal price,
            String imageUrl,
            boolean available,
            List<PublicExtra> extras) {}

    public record PublicCategory(Long id, String name, List<PublicProduct> products) {}

    public record PublicDiscount(
            String name,
            String valueType,
            BigDecimal value,
            String scope,
            List<Long> categoryIds,
            List<String> categoryNames,
            BigDecimal minOrderAmount) {}

    public record PublicCatalog(
            List<PublicCategory> categories, List<PublicExtra> extras, List<PublicDiscount> discounts) {}

    public record CategoryBody(String name, int sortOrder, boolean active) {}

    public record ProductBody(
            Long categoryId,
            String name,
            String description,
            BigDecimal price,
            int sortOrder,
            List<Long> extraIds) {}

    public record ExtraBody(String name, BigDecimal price, boolean available, boolean active, Long categoryId) {}

    public record AvailabilityPatch(Boolean available) {}

    public record SettingsBody(
            String name,
            @jakarta.validation.constraints.Size(max = 32) String whatsappE164,
            String address,
            boolean deliveryEnabled,
            boolean pickupEnabled,
            BigDecimal deliveryFee,
            BigDecimal minOrderAmount,
            String hoursText,
            String instagramUrl) {}

    public record OpenPatch(Boolean open) {}

    public record StatusPatch(String status) {}

    public record PaymentPatch(@jakarta.validation.constraints.NotNull Boolean paid) {}
}
