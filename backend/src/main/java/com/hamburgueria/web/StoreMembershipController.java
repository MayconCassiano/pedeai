package com.hamburgueria.web;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.security.StorePrincipal;
import java.util.Comparator;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/stores")
public class StoreMembershipController {

    private final StoreRepository storeRepository;

    public StoreMembershipController(StoreRepository storeRepository) {
        this.storeRepository = storeRepository;
    }

    @GetMapping
    public List<StoreLink> list() {
        StorePrincipal principal = requireStoreAdmin();
        return storeRepository.findAllById(principal.storeIds()).stream()
                .sorted(Comparator.comparing(Store::getTradeName, String.CASE_INSENSITIVE_ORDER))
                .map(store -> new StoreLink(store.getSlug(), store.getTradeName(), store.getStatus().name()))
                .toList();
    }

    private static StorePrincipal requireStoreAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getDetails() instanceof StorePrincipal principal)) {
            throw new ApiException(401, "Não autenticado");
        }
        if (principal.role() != Role.STORE_ADMIN) {
            throw new ApiException(403, "Acesso negado");
        }
        return principal;
    }

    public record StoreLink(String slug, String tradeName, String status) {}
}
