package com.hamburgueria.web.dto;

import com.hamburgueria.domain.StoreInviteStatus;
import java.time.Instant;
import java.util.List;

public final class StoreInviteDtos {

    private StoreInviteDtos() {}

    public record CreateBody(String email) {}

    public record Created(
            Long id,
            String email,
            Instant createdAt,
            Instant expiresAt,
            StoreInviteStatus status,
            String inviteUrl) {}

    public record Summary(
            Long id,
            String email,
            Instant createdAt,
            Instant expiresAt,
            Instant usedAt,
            Instant revokedAt,
            StoreInviteStatus status) {}

    public record ListResponse(List<Summary> items) {}

    public record TokenBody(String token) {}

    public record AcceptBody(String token, String password) {}

    public record Validation(StoreInviteStatus status, String email, String storeName) {}

    public record Accepted(String email, String storeSlug, boolean createdAccount) {}
}