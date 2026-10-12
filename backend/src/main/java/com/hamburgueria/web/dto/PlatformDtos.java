package com.hamburgueria.web.dto;

import com.hamburgueria.domain.StoreStatus;
import java.time.Instant;
import java.util.List;

public final class PlatformDtos {

    private PlatformDtos() {}

    public record Overview(long totalStores, long activeStores, long suspendedStores, long legacyStores) {}

    public record StoreSummary(
            Long id,
            String tradeName,
            String slug,
            StoreStatus status,
            Instant createdAt,
            boolean legacy,
            long adminCount) {}

    public record StorePage(List<StoreSummary> items, long total, int page, int size, Overview counts) {}

    public record StoreCreateBody(
            String tradeName, String slug, String whatsappE164, String address, String ownerEmail) {}

    /**
     * Returned only by store creation. {@code inviteUrl} carries the one-time token and must not be copied onto list or detail responses.
     */
    public record StoreCreated(
            Long id,
            String tradeName,
            String slug,
            StoreStatus status,
            Instant createdAt,
            boolean legacy,
            long adminCount,
            String ownerEmail,
            Instant inviteExpiresAt,
            String inviteUrl,
            String catalogUrl) {}

    public record StoreUpdateBody(String tradeName, String slug) {}

    public record MemberLink(Long userId, String email, String role, boolean enabled, Instant linkedAt) {}

    public record MemberCreateBody(String email) {}
}