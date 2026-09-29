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
class AdminBootstrapTest {

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @Test
    void createsInitialAdminOnlyWhenDatabaseIsEmpty() {
        when(userRepository.count()).thenReturn(0L);
        when(passwordEncoder.encode("admin123")).thenReturn("hashed");
        AdminBootstrap bootstrap =
                new AdminBootstrap(userRepository, passwordEncoder, "  Admin@Shop.COM ", "admin123");
        bootstrap.run(null);
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assert saved.getEmail().equals("admin@shop.com");
        assert saved.getPasswordHash().equals("hashed");
        assert saved.getRole() == Role.ADMIN;
        assert saved.isEnabled();
        assert saved.getTokenVersion() == 0;
    }

    @Test
    void doesNotCreateOrOverwriteWhenAnyUserAlreadyExists() {
        when(userRepository.count()).thenReturn(1L);
        AdminBootstrap bootstrap =
                new AdminBootstrap(userRepository, passwordEncoder, "admin@hamburgueria.local", "admin123");
        bootstrap.run(null);
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void failsWhenInitialCredentialsAreMissing() {
        when(userRepository.count()).thenReturn(0L);
        AdminBootstrap bootstrap = new AdminBootstrap(userRepository, passwordEncoder, "", "");
        assertThatThrownBy(() -> bootstrap.run(null)).isInstanceOf(IllegalStateException.class);
    }
}
