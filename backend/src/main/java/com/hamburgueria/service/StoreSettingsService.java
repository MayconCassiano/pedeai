package com.hamburgueria.service;

import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.repository.StoreSettingsRepository;
import com.hamburgueria.web.ApiException;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoreSettingsService {

    public static final String CLOSED_MESSAGE = "Estamos fechados no momento";

    private final StoreSettingsRepository repository;
    private final StoreContext storeContext;

    public StoreSettingsService(StoreSettingsRepository repository, StoreContext storeContext) {
        this.repository = repository;
        this.storeContext = storeContext;
    }

    @Transactional(readOnly = true)
    public StoreSettings get() {
        return repository.findLegacy()
                .orElseThrow(() -> new ApiException(500, "Loja não configurada"));
    }

    @Transactional(readOnly = true)
    public StoreSettings getForStore(Long storeId) {
        return repository.findByStore_Id(storeId)
                .orElseThrow(() -> new ApiException(500, "Loja não configurada"));
    }

    @Transactional
    public StoreSettings update(
            String name,
            String whatsappE164,
            String address,
            boolean deliveryEnabled,
            boolean pickupEnabled,
            BigDecimal deliveryFee,
            BigDecimal minOrderAmount,
            String hoursText,
            String instagramUrl) {
        return update(
                storeContext.requireLegacyStore(),
                name,
                whatsappE164,
                address,
                deliveryEnabled,
                pickupEnabled,
                deliveryFee,
                minOrderAmount,
                hoursText,
                instagramUrl);
    }

    @Transactional
    public StoreSettings update(
            Store store,
            String name,
            String whatsappE164,
            String address,
            boolean deliveryEnabled,
            boolean pickupEnabled,
            BigDecimal deliveryFee,
            BigDecimal minOrderAmount,
            String hoursText,
            String instagramUrl) {
        StoreSettings settings = repository.lockByStoreIdForUpdate(store.getId())
                .orElseThrow(() -> new ApiException(500, "Loja não configurada"));
        settings.setName(name);
        settings.setWhatsappE164(WhatsAppE164.requireValid(whatsappE164));
        settings.setAddress(address);
        settings.setDeliveryEnabled(deliveryEnabled);
        settings.setPickupEnabled(pickupEnabled);
        settings.setDeliveryFee(deliveryFee);
        settings.setMinOrderAmount(minOrderAmount);
        settings.setHoursText(hoursText);
        settings.setInstagramUrl(blankToNull(instagramUrl));
        return settings;
    }

    @Transactional
    public StoreSettings setOpen(boolean open) {
        return setOpen(storeContext.requireLegacyStore(), open);
    }

    @Transactional
    public StoreSettings setOpen(Store store, boolean open) {
        StoreSettings settings = repository.lockByStoreIdForUpdate(store.getId())
                .orElseThrow(() -> new ApiException(500, "Loja não configurada"));
        settings.setOpen(open);
        return settings;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
