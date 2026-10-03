package com.hamburgueria.service;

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

    public StoreSettingsService(StoreSettingsRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public StoreSettings get() {
        return repository.findAll().stream().findFirst()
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
        StoreSettings settings = get();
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
        StoreSettings settings = repository.lockFirstForUpdate()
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
