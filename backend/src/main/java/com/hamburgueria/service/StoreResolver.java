package com.hamburgueria.service;

import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreStatus;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.security.StorePrincipal;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.RequestStoreHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves a store from the URL slug. A store id sent by the browser is never consulted.
 */
@Service
public class StoreResolver {

    static final String NOT_FOUND = "Loja não encontrada";

    private final StoreRepository storeRepository;

    public StoreResolver(StoreRepository storeRepository) {
        this.storeRepository = storeRepository;
    }

    @Transactional(readOnly = true)
    public Store requirePublic(String slug) {
        Store store = find(slug);
        if (store.getStatus() != StoreStatus.ACTIVE) {
            throw new ApiException(404, NOT_FOUND);
        }
        RequestStoreHolder.bind(store);
        return store;
    }

    /**
     * Store operators may still manage a suspended store they belong to.
     * Missing slugs and missing memberships use the same 404 so existence is not disclosed.
     */
    @Transactional(readOnly = true)
    public Store requireMember(String slug, StorePrincipal principal) {
        Store store = find(slug);
        if (principal == null || !principal.memberOf(store.getId())) {
            throw new ApiException(404, NOT_FOUND);
        }
        RequestStoreHolder.bind(store);
        return store;
    }

    private Store find(String slug) {
        if (!StoreSlugs.isValid(slug)) {
            throw new ApiException(404, NOT_FOUND);
        }
        return storeRepository.findBySlug(slug).orElseThrow(() -> new ApiException(404, NOT_FOUND));
    }
}
