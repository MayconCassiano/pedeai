package com.hamburgueria.domain;

public enum Role {
    /** Current global administrator. Keeps access to {@code /api/admin}. */
    ADMIN,
    /** SaaS owner. Access is limited to {@code /api/platform}. */
    PLATFORM_ADMIN,
    /** Store operator. Authority is limited to rows in {@code store_memberships}. */
    STORE_ADMIN,
    USER
}
