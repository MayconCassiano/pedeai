package com.hamburgueria.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PlatformAdminBootstrapTest {

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @Test
    void createsPlatformOwnerWhenCredentialsAreSetAndNoneExists() {
        when(userRepository.existsByRole(Role.PLATFORM_ADMIN)).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("dono@pedeai.test")).thenReturn(false);
        when(passwordEncoder.encode("senhaForte1")).thenReturn("hashed");
        PlatformAdminBootstrap bootstrap = new PlatformAdminBootstrap(
                userRepository, passwordEncoder, "  Dono@Pedeai.TEST ", "senhaForte1");
        bootstrap.run(null);
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assert saved.getEmail().equals("dono@pedeai.test");
        assert saved.getRole() == Role.PLATFORM_ADMIN;
        assert saved.getPasswordHash().equals("hashed");
        assert saved.isEnabled();
    }

    @Test
    void skipsWhenCredentialsAreAbsent() {
        new PlatformAdminBootstrap(userRepository, passwordEncoder, "", "").run(null);
        verify(userRepository, never()).existsByRole(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void doesNotCreateASecondPlatformOwner() {
        when(userRepository.existsByRole(Role.PLATFORM_ADMIN)).thenReturn(true);
        new PlatformAdminBootstrap(userRepository, passwordEncoder, "dono@pedeai.test", "senhaForte1").run(null);
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void doesNotPromoteAnExistingAccount() {
        when(userRepository.existsByRole(Role.PLATFORM_ADMIN)).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("admin@hamburgueria.local")).thenReturn(true);
        new PlatformAdminBootstrap(userRepository, passwordEncoder, "admin@hamburgueria.local", "senhaForte1")
                .run(null);
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void failsWhenOnlyOneCredentialIsSet() {
        assertThatThrownBy(() ->
                        new PlatformAdminBootstrap(userRepository, passwordEncoder, "dono@pedeai.test", "").run(null))
                .isInstanceOf(IllegalStateException.class);
        verify(userRepository, never()).save(any());
    }
}