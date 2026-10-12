package com.hamburgueria.service;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreMembership;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.domain.StoreStatus;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.StoreMembershipRepository;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.repository.StoreSettingsRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.validation.EmailAddresses;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.PlatformDtos;
import com.hamburgueria.web.dto.StoreInviteDtos;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlatformStoreService {

    static final String LAST_MEMBERSHIP_MESSAGE =
            "Este é o último vínculo do usuário. Confirme a remoção para continuar.";

    private final StoreService storeService;
    private final StoreRepository storeRepository;
    private final StoreSettingsRepository storeSettingsRepository;
    private final StoreMembershipRepository storeMembershipRepository;
    private final UserRepository userRepository;
    private final StoreInviteService storeInviteService;
    private final String publicAppUrl;

    public PlatformStoreService(
            StoreService storeService,
            StoreRepository storeRepository,
            StoreSettingsRepository storeSettingsRepository,
            StoreMembershipRepository storeMembershipRepository,
            UserRepository userRepository,
            StoreInviteService storeInviteService,
            @Value("${app.public-app-url}") String publicAppUrl) {
        this.storeService = storeService;
        this.storeRepository = storeRepository;
        this.storeSettingsRepository = storeSettingsRepository;
        this.storeMembershipRepository = storeMembershipRepository;
        this.userRepository = userRepository;
        this.storeInviteService = storeInviteService;
        this.publicAppUrl = publicAppUrl == null ? "" : publicAppUrl.trim().replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public PlatformDtos.Overview overview() {
        return new PlatformDtos.Overview(
                storeRepository.count(),
                storeRepository.countByStatus(StoreStatus.ACTIVE),
                storeRepository.countByStatus(StoreStatus.SUSPENDED),
                storeRepository.countByLegacyTrue());
    }

    @Transactional(readOnly = true)
    public PlatformDtos.StorePage list(String query, StoreStatus status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 20 : Math.min(size, 100);
        String q = query == null ? "" : query.trim();
        Page<Store> result = storeRepository.search(
                q,
                status,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "tradeName")));
        Map<Long, Long> adminCounts = adminCounts();
        List<PlatformDtos.StoreSummary> items = result.getContent().stream()
                .map(store -> toSummary(store, adminCounts.getOrDefault(store.getId(), 0L)))
                .toList();
        return new PlatformDtos.StorePage(items, result.getTotalElements(), safePage, safeSize, overview());
    }

    @Transactional(readOnly = true)
    public PlatformDtos.StoreSummary get(Long id) {
        Store store = requireStore(id);
        return toSummary(store, storeMembershipRepository.countByStoreId(store.getId()));
    }

    @Transactional
    public PlatformDtos.StoreCreated create(PlatformDtos.StoreCreateBody body, Long createdByUserId) {
        if (body == null) {
            throw new ApiException(400, "Informe os dados da loja");
        }
        String ownerEmail = EmailAddresses.requireValid(body.ownerEmail());
        String whatsapp = WhatsAppE164.requireValid(body.whatsappE164());
        String address = requireAddress(body.address());
        Store store = storeService.create(body.tradeName(), body.slug());
        StoreSettings settings = new StoreSettings();
        settings.setStore(store);
        settings.setName(store.getTradeName());
        settings.setWhatsappE164(whatsapp);
        settings.setAddress(address);
        settings.setDeliveryEnabled(false);
        settings.setPickupEnabled(true);
        settings.setDeliveryFee(BigDecimal.ZERO.setScale(2));
        settings.setMinOrderAmount(BigDecimal.ZERO.setScale(2));
        settings.setHoursText(null);
        settings.setInstagramUrl(null);
        settings.setOpen(false);
        storeSettingsRepository.saveAndFlush(settings);
        StoreInviteDtos.Created invite = storeInviteService.create(store.getId(), ownerEmail, createdByUserId);
        PlatformDtos.StoreSummary summary = toSummary(store, 0);
        return new PlatformDtos.StoreCreated(
                summary.id(),
                summary.tradeName(),
                summary.slug(),
                summary.status(),
                summary.createdAt(),
                summary.legacy(),
                summary.adminCount(),
                invite.email(),
                invite.expiresAt(),
                invite.inviteUrl(),
                publicAppUrl + "/loja/" + summary.slug());
    }

    @Transactional
    public PlatformDtos.StoreSummary update(Long id, PlatformDtos.StoreUpdateBody body) {
        if (body == null) {
            throw new ApiException(400, "Informe os dados da loja");
        }
        Store store = requireStore(id);
        String tradeName = body.tradeName() == null ? "" : body.tradeName().trim();
        if (tradeName.isEmpty() || tradeName.length() > 255) {
            throw new ApiException(400, "Nome comercial inválido");
        }
        store.setTradeName(tradeName);
        if (body.slug() != null && !body.slug().isBlank() && !body.slug().equals(store.getSlug())) {
            if (store.isLegacy()) {
                throw new ApiException(400, "O slug da loja legada não pode ser alterado");
            }
            String slug = StoreSlugs.requireValid(body.slug());
            if (storeRepository.existsBySlugAndIdNot(slug, store.getId())) {
                throw new ApiException(409, "Slug já utilizado");
            }
            store.setSlug(slug);
        }
        return toSummary(storeRepository.saveAndFlush(store), storeMembershipRepository.countByStoreId(store.getId()));
    }

    @Transactional
    public PlatformDtos.StoreSummary activate(Long id) {
        return setStatus(id, StoreStatus.ACTIVE);
    }

    @Transactional
    public PlatformDtos.StoreSummary suspend(Long id) {
        return setStatus(id, StoreStatus.SUSPENDED);
    }

    @Transactional(readOnly = true)
    public List<PlatformDtos.MemberLink> members(Long storeId) {
        requireStore(storeId);
        List<StoreMembership> memberships = storeMembershipRepository.findByStoreIdOrderByCreatedAtAsc(storeId);
        Map<Long, User> users = new HashMap<>();
        userRepository
                .findAllById(memberships.stream().map(StoreMembership::getUserId).toList())
                .forEach(user -> users.put(user.getId(), user));
        return memberships.stream()
                .map(membership -> {
                    User user = users.get(membership.getUserId());
                    if (user == null) {
                        return new PlatformDtos.MemberLink(
                                membership.getUserId(), null, Role.STORE_ADMIN.name(), false, membership.getCreatedAt());
                    }
                    return new PlatformDtos.MemberLink(
                            user.getId(),
                            user.getEmail(),
                            user.getRole().name(),
                            user.isEnabled(),
                            membership.getCreatedAt());
                })
                .toList();
    }

    @Transactional
    public PlatformDtos.MemberLink addMember(Long storeId, PlatformDtos.MemberCreateBody body) {
        Store store = requireStore(storeId);
        if (body == null) {
            throw new ApiException(400, "Informe o e-mail do administrador");
        }
        String email = EmailAddresses.requireValid(body.email());
        User user = userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(404, "Usuário não encontrado"));
        if (user.getRole() != Role.STORE_ADMIN) {
            throw new ApiException(400, "Somente administradores de loja podem ser vinculados");
        }
        if (!user.isEnabled()) {
            throw new ApiException(400, "Usuário indisponível");
        }
        if (storeMembershipRepository.existsByStoreIdAndUserId(store.getId(), user.getId())) {
            throw new ApiException(409, "Usuário já vinculado a esta loja");
        }
        StoreMembership membership = new StoreMembership();
        membership.setUser(user);
        membership.setStore(store);
        storeMembershipRepository.saveAndFlush(membership);
        return new PlatformDtos.MemberLink(
                user.getId(), user.getEmail(), user.getRole().name(), user.isEnabled(), membership.getCreatedAt());
    }

    @Transactional
    public void removeMember(Long storeId, Long userId, boolean confirmLastMembership) {
        requireStore(storeId);
        StoreMembership membership = storeMembershipRepository
                .findByStoreIdAndUserId(storeId, userId)
                .orElseThrow(() -> new ApiException(404, "Vínculo não encontrado"));
        if (storeMembershipRepository.countByUserId(userId) <= 1 && !confirmLastMembership) {
            throw new ApiException(400, LAST_MEMBERSHIP_MESSAGE);
        }
        storeMembershipRepository.delete(membership);
        storeMembershipRepository.flush();
    }

    private PlatformDtos.StoreSummary setStatus(Long id, StoreStatus status) {
        Store store = requireStore(id);
        store.setStatus(status);
        return toSummary(storeRepository.saveAndFlush(store), storeMembershipRepository.countByStoreId(store.getId()));
    }

    private Store requireStore(Long id) {
        if (id == null || id <= 0) {
            throw new ApiException(404, "Loja não encontrada");
        }
        return storeRepository.findById(id).orElseThrow(() -> new ApiException(404, "Loja não encontrada"));
    }

    private Map<Long, Long> adminCounts() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : storeMembershipRepository.countGroupedByStoreId()) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static PlatformDtos.StoreSummary toSummary(Store store, long adminCount) {
        return new PlatformDtos.StoreSummary(
                store.getId(),
                store.getTradeName(),
                store.getSlug(),
                store.getStatus(),
                store.getCreatedAt(),
                store.isLegacy(),
                adminCount);
    }

    private static String requireAddress(String address) {
        String value = address == null ? "" : address.trim();
        if (value.isEmpty() || value.length() > 500) {
            throw new ApiException(400, "Endereço inválido");
        }
        return value;
    }
}