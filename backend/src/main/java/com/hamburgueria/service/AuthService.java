package com.hamburgueria.service;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.validation.EmailAddresses;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    static final String GENERIC_FAILURE = "invalid";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("invalid-login-placeholder");
    }

    public String login(String email, String password) {
        String normalized = EmailAddresses.requireValid(email);
        User user = userRepository.findByEmailIgnoreCase(normalized).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyHash;
        boolean matches = passwordEncoder.matches(password == null ? "" : password, hash);
        if (user == null || !user.isEnabled() || user.getRole() != Role.ADMIN || !matches) {
            throw new BadCredentialsException(GENERIC_FAILURE);
        }
        return jwtService.generate(user);
    }
}
