package com.hamburgueria.service;

import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.web.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves the legacy store used by the unscoped public and admin APIs.
 * Slug routes resolve their store in {@link StoreResolver} and pass it explicitly.
 * A store id sent by the browser is never accepted as authorization.
 */
@Service
public class StoreContext {

    private final StoreRepository storeRepository;

    public StoreContext(StoreRepository storeRepository) {
        this.storeRepository = storeRepository;
    }

    @Transactional(readOnly = true)
    public Store requireLegacyStore() {
        return storeRepository.findByLegacyTrue()
                .orElseThrow(() -> new ApiException(500, "Loja não configurada"));
    }
}
