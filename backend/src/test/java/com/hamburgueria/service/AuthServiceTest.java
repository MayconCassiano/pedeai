package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.StoreMembershipRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.validation.EmailAddresses;
import com.hamburgueria.web.ApiException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    UserRepository userRepository;

    @Mock
    StoreMembershipRepository storeMembershipRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    JwtService jwtService;

    AuthService authService;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode("invalid-login-placeholder")).thenReturn("dummy-hash");
        authService = new AuthService(userRepository, storeMembershipRepository, passwordEncoder, jwtService);
    }

    @Test
    void loginReturnsTokenForActiveAdmin() {
        User user = admin("admin@loja.com", true);
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret", "hash")).thenReturn(true);
        when(jwtService.generate(user)).thenReturn("jwt");
        assertThat(authService.login("  Admin@Loja.com ", "secret")).isEqualTo("jwt");
    }

    @Test
    void loginFailsWithSameErrorWhenEmailIsUnknown() {
        when(userRepository.findByEmailIgnoreCase("ghost@loja.com")).thenReturn(Optional.empty());
        when(passwordEncoder.matches("secret", "dummy-hash")).thenReturn(false);
        assertThatThrownBy(() -> authService.login("ghost@loja.com", "secret"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage(AuthService.GENERIC_FAILURE);
        verify(passwordEncoder).matches("secret", "dummy-hash");
    }

    @Test
    void loginFailsWhenPasswordDoesNotMatch() {
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.of(admin("admin@loja.com", true)));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);
        assertThatThrownBy(() -> authService.login("admin@loja.com", "wrong"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage(AuthService.GENERIC_FAILURE);
    }

    @Test
    void loginFailsWhenUserIsDisabled() {
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.of(admin("admin@loja.com", false)));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);
        assertThatThrownBy(() -> authService.login("admin@loja.com", "secret"))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void loginRejectsInvalidEmailBeforeLookup() {
        assertThatThrownBy(() -> authService.login("admin", "secret"))
                .isInstanceOf(ApiException.class)
                .hasMessage(EmailAddresses.INVALID_MESSAGE)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(400);
        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
    }

    @Test
    void loginReturnsTokenForPlatformAdmin() {
        User user = admin("dono@pedeai.test", true);
        user.setRole(Role.PLATFORM_ADMIN);
        when(userRepository.findByEmailIgnoreCase("dono@pedeai.test")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret", "hash")).thenReturn(true);
        when(jwtService.generate(user)).thenReturn("platform-jwt");
        assertThat(authService.login("dono@pedeai.test", "secret")).isEqualTo("platform-jwt");
    }

    @Test
    void loginFailsWhenRoleIsNotAdmin() {
        User user = admin("staff@loja.com", true);
        user.setRole(Role.USER);
        when(userRepository.findByEmailIgnoreCase("staff@loja.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);
        assertThatThrownBy(() -> authService.login("staff@loja.com", "secret"))
                .isInstanceOf(BadCredentialsException.class);
    }

    private static User admin(String email, boolean enabled) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("hash");
        user.setRole(Role.ADMIN);
        user.setEnabled(enabled);
        user.setTokenVersion(0);
        return user;
    }
}
