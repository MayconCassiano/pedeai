package com.hamburgueria.service;

import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreStatus;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.web.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoreService {

    private final StoreRepository storeRepository;

    public StoreService(StoreRepository storeRepository) {
        this.storeRepository = storeRepository;
    }

    @Transactional
    public Store create(String tradeName, String slug) {
        String normalizedName = tradeName == null ? "" : tradeName.trim();
        if (normalizedName.isEmpty() || normalizedName.length() > 255) {
            throw new ApiException(400, "Nome comercial inválido");
        }
        String normalizedSlug = StoreSlugs.requireValid(slug);
        if (storeRepository.existsBySlug(normalizedSlug)) {
            throw new ApiException(409, "Slug já utilizado");
        }
        Store store = new Store();
        store.setTradeName(normalizedName);
        store.setSlug(normalizedSlug);
        store.setStatus(StoreStatus.ACTIVE);
        store.setLegacy(false);
        try {
            return storeRepository.saveAndFlush(store);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(409, "Slug já utilizado");
        }
    }
}
