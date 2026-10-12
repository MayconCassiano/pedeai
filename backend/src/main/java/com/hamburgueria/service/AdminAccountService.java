package com.hamburgueria.service;

import com.hamburgueria.domain.User;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.validation.EmailAddresses;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.AdminAccountDtos;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAccountService {

    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminAccountService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public AdminAccountDtos.AccountResponse currentAccount(String emailFromJwt) {
        return new AdminAccountDtos.AccountResponse(requireCurrentUser(emailFromJwt).getEmail());
    }

    @Transactional
    public void changeEmail(String emailFromJwt, String newEmail, String currentPassword) {
        User user = requireCurrentUser(emailFromJwt);
        requireCurrentPassword(user, currentPassword);
        String normalized = EmailAddresses.requireValid(newEmail);
        if (normalized.equalsIgnoreCase(user.getEmail())) {
            throw new ApiException(400, "Informe um e-mail diferente do atual");
        }
        if (userRepository.findByEmailIgnoreCase(normalized)
                .filter(existing -> !existing.getId().equals(user.getId()))
                .isPresent()) {
            throw new ApiException(409, "Este e-mail não está disponível");
        }
        user.setEmail(normalized);
        user.incrementTokenVersion();
        userRepository.save(user);
    }

    @Transactional
    public void changePassword(String emailFromJwt, String currentPassword, String newPassword) {
        User user = requireCurrentUser(emailFromJwt);
        requireCurrentPassword(user, currentPassword);
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new ApiException(400, "A nova senha deve ter pelo menos " + MIN_PASSWORD_LENGTH + " caracteres");
        }
        if (newPassword.length() > MAX_PASSWORD_LENGTH) {
            throw new ApiException(400, "A nova senha deve ter no máximo " + MAX_PASSWORD_LENGTH + " caracteres");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ApiException(400, "A nova senha deve ser diferente da atual");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.incrementTokenVersion();
        userRepository.save(user);
    }

    private User requireCurrentUser(String emailFromJwt) {
        if (emailFromJwt == null || emailFromJwt.isBlank()) {
            throw new ApiException(401, "Não autenticado");
        }
        return userRepository
                .findByEmailIgnoreCase(emailFromJwt.trim())
                .orElseThrow(() -> new ApiException(401, "Não autenticado"));
    }

    private void requireCurrentPassword(User user, String currentPassword) {
        if (currentPassword == null
                || currentPassword.isBlank()
                || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ApiException(400, "Senha atual incorreta");
        }
    }
}
