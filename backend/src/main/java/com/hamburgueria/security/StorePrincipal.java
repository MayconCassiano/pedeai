package com.hamburgueria.security;

import com.hamburgueria.domain.Role;
import java.util.Set;

/**
 * Store ids come from {@code store_memberships} loaded in the authentication filter.
 * A value sent by the browser is never copied into this principal.
 */
public record StorePrincipal(Long userId, Role role, Set<Long> storeIds) {

    public StorePrincipal {
        storeIds = storeIds == null ? Set.of() : Set.copyOf(storeIds);
    }

    public boolean globalOperator() {
        return role == Role.ADMIN || role == Role.PLATFORM_ADMIN;
    }

    public boolean memberOf(Long storeId) {
        return storeId != null && storeIds.contains(storeId);
    }
}
