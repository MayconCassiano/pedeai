package com.hamburgueria.web;

import com.hamburgueria.domain.Store;

/**
 * Request-scoped marker. The store that authorizes a write is the {@link Store} argument
 * resolved from the path, not this holder. The holder is cleared at the end of every request
 * so a later request on the same thread cannot observe it.
 */
public final class RequestStoreHolder {

    private static final ThreadLocal<Store> CURRENT = new ThreadLocal<>();

    private RequestStoreHolder() {
    }

    public static void bind(Store store) {
        CURRENT.set(store);
    }

    public static Store current() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
