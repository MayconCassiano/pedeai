package com.hamburgueria.web;

import com.hamburgueria.domain.StoreInviteStatus;
import com.hamburgueria.service.StoreInviteService;
import com.hamburgueria.web.dto.StoreInviteDtos;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/invites")
public class PublicInviteController {

    private final StoreInviteService storeInviteService;

    public PublicInviteController(StoreInviteService storeInviteService) {
        this.storeInviteService = storeInviteService;
    }

    @PostMapping("/validate")
    public StoreInviteDtos.Validation validate(@RequestBody StoreInviteDtos.TokenBody body) {
        StoreInviteDtos.Validation result = storeInviteService.validate(body == null ? null : body.token());
        if (result.status() == null) {
            return new StoreInviteDtos.Validation(StoreInviteStatus.INVALID, null, null);
        }
        return result;
    }

    @PostMapping("/accept")
    public StoreInviteDtos.Accepted accept(@RequestBody StoreInviteDtos.AcceptBody body) {
        if (body == null) {
            throw new ApiException(400, "Não foi possível aceitar o convite.");
        }
        return storeInviteService.accept(body.token(), body.password());
    }
}