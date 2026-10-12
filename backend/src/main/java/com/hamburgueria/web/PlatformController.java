package com.hamburgueria.web;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.StoreStatus;
import com.hamburgueria.security.StorePrincipal;
import com.hamburgueria.service.PlatformStoreService;
import com.hamburgueria.service.StoreInviteService;
import com.hamburgueria.web.dto.PlatformDtos;
import com.hamburgueria.web.dto.StoreInviteDtos;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/platform")
public class PlatformController {

    private final PlatformStoreService platformStoreService;
    private final StoreInviteService storeInviteService;

    public PlatformController(PlatformStoreService platformStoreService, StoreInviteService storeInviteService) {
        this.platformStoreService = platformStoreService;
        this.storeInviteService = storeInviteService;
    }

    @GetMapping("/overview")
    public PlatformDtos.Overview overview() {
        requirePlatformAdmin();
        return platformStoreService.overview();
    }

    @GetMapping("/stores")
    public PlatformDtos.StorePage stores(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) StoreStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        requirePlatformAdmin();
        return platformStoreService.list(q, status, page, size);
    }

    @PostMapping("/stores")
    public PlatformDtos.StoreCreated create(@RequestBody PlatformDtos.StoreCreateBody body) {
        StorePrincipal principal = requirePlatformAdmin();
        return platformStoreService.create(body, principal.userId());
    }

    @GetMapping("/stores/{id}")
    public PlatformDtos.StoreSummary store(@PathVariable Long id) {
        requirePlatformAdmin();
        return platformStoreService.get(id);
    }

    @PatchMapping("/stores/{id}")
    public PlatformDtos.StoreSummary update(@PathVariable Long id, @RequestBody PlatformDtos.StoreUpdateBody body) {
        requirePlatformAdmin();
        return platformStoreService.update(id, body);
    }

    @PostMapping("/stores/{id}/activate")
    public PlatformDtos.StoreSummary activate(@PathVariable Long id) {
        requirePlatformAdmin();
        return platformStoreService.activate(id);
    }

    @PostMapping("/stores/{id}/suspend")
    public PlatformDtos.StoreSummary suspend(@PathVariable Long id) {
        requirePlatformAdmin();
        return platformStoreService.suspend(id);
    }

    @GetMapping("/stores/{id}/members")
    public List<PlatformDtos.MemberLink> members(@PathVariable Long id) {
        requirePlatformAdmin();
        return platformStoreService.members(id);
    }

    @PostMapping("/stores/{id}/members")
    public PlatformDtos.MemberLink addMember(
            @PathVariable Long id, @RequestBody PlatformDtos.MemberCreateBody body) {
        requirePlatformAdmin();
        return platformStoreService.addMember(id, body);
    }

    @DeleteMapping("/stores/{id}/members/{userId}")
    public void removeMember(
            @PathVariable Long id,
            @PathVariable Long userId,
            @RequestParam(defaultValue = "false") boolean confirmLastMembership) {
        requirePlatformAdmin();
        platformStoreService.removeMember(id, userId, confirmLastMembership);
    }

    @GetMapping("/stores/{id}/invites")
    public List<StoreInviteDtos.Summary> invites(@PathVariable Long id) {
        requirePlatformAdmin();
        return storeInviteService.list(id);
    }

    @PostMapping("/stores/{id}/invites")
    public StoreInviteDtos.Created createInvite(
            @PathVariable Long id, @RequestBody StoreInviteDtos.CreateBody body) {
        StorePrincipal principal = requirePlatformAdmin();
        return storeInviteService.create(id, body == null ? null : body.email(), principal.userId());
    }

    @DeleteMapping("/stores/{id}/invites/{inviteId}")
    public void revokeInvite(@PathVariable Long id, @PathVariable Long inviteId) {
        requirePlatformAdmin();
        storeInviteService.revoke(id, inviteId);
    }

    private static StorePrincipal requirePlatformAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getDetails() instanceof StorePrincipal principal)) {
            throw new ApiException(401, "Não autenticado");
        }
        if (principal.role() != Role.PLATFORM_ADMIN) {
            throw new ApiException(403, "Acesso negado");
        }
        return principal;
    }
}