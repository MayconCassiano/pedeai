package com.hamburgueria.web;

import com.hamburgueria.service.AdminAccountService;
import com.hamburgueria.web.dto.AdminAccountDtos;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/account")
public class AdminAccountController {

    private final AdminAccountService adminAccountService;

    public AdminAccountController(AdminAccountService adminAccountService) {
        this.adminAccountService = adminAccountService;
    }

    @GetMapping
    public AdminAccountDtos.AccountResponse current(Authentication authentication) {
        return adminAccountService.currentAccount(principalEmail(authentication));
    }

    @PatchMapping("/email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeEmail(
            Authentication authentication, @Valid @RequestBody AdminAccountDtos.ChangeEmailRequest request) {
        adminAccountService.changeEmail(
                principalEmail(authentication), request.getEmail(), request.getCurrentPassword());
    }

    @PatchMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            Authentication authentication, @Valid @RequestBody AdminAccountDtos.ChangePasswordRequest request) {
        adminAccountService.changePassword(
                principalEmail(authentication), request.getCurrentPassword(), request.getNewPassword());
    }

    private static String principalEmail(Authentication authentication) {
        return authentication == null ? null : authentication.getName();
    }
}
