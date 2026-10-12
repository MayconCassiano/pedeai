package com.hamburgueria.security;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.service.AdminAccountService;
import com.hamburgueria.validation.EmailAddresses;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(2)
public class PlatformAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PlatformAdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public PlatformAdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.platform-admin.email:}") String email,
            @Value("${app.platform-admin.password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email == null ? "" : email.trim().toLowerCase();
        this.password = password == null ? "" : password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() && password.isBlank()) {
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            throw new IllegalStateException(
                    "PLATFORM_ADMIN_EMAIL and PLATFORM_ADMIN_PASSWORD must both be set to create the platform owner");
        }
        if (!EmailAddresses.isValid(email)) {
            throw new IllegalStateException("PLATFORM_ADMIN_EMAIL is invalid");
        }
        if (password.length() < AdminAccountService.MIN_PASSWORD_LENGTH
                || password.length() > AdminAccountService.MAX_PASSWORD_LENGTH) {
            throw new IllegalStateException("PLATFORM_ADMIN_PASSWORD does not meet the password policy");
        }
        if (userRepository.existsByRole(Role.PLATFORM_ADMIN)) {
            return;
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.warn("PLATFORM_ADMIN bootstrap skipped: email already belongs to another account");
            return;
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(Role.PLATFORM_ADMIN);
        user.setEnabled(true);
        user.setTokenVersion(0);
        userRepository.save(user);
        log.info("PLATFORM_ADMIN bootstrap created the platform owner account");
    }
}