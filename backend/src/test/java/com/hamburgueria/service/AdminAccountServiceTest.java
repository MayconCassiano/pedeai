package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.validation.EmailAddresses;
import com.hamburgueria.web.ApiException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminAccountServiceTest {

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    AdminAccountService service;

    @BeforeEach
    void setUp() {
        service = new AdminAccountService(userRepository, passwordEncoder);
    }

    @Test
    void changeEmailUsesJwtIdentityAndIncrementsTokenVersion() {
        User user = admin(1L, "admin@loja.com", 2);
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("atual", "hash")).thenReturn(true);
        when(userRepository.findByEmailIgnoreCase("novo@loja.com")).thenReturn(Optional.empty());
        service.changeEmail("admin@loja.com", "  Novo@Loja.com ", "atual");
        assertThat(user.getEmail()).isEqualTo("novo@loja.com");
        assertThat(user.getTokenVersion()).isEqualTo(3);
        verify(userRepository).save(user);
    }

    @Test
    void changeEmailRejectsDuplicate() {
        User user = admin(1L, "admin@loja.com", 0);
        User other = admin(2L, "outro@loja.com", 0);
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("atual", "hash")).thenReturn(true);
        when(userRepository.findByEmailIgnoreCase("outro@loja.com")).thenReturn(Optional.of(other));
        assertThatThrownBy(() -> service.changeEmail("admin@loja.com", "outro@loja.com", "atual"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("não está disponível")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(409);
    }

    @Test
    void changeEmailRejectsInvalidFormatAfterCurrentPassword() {
        User user = admin(1L, "admin@loja.com", 0);
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("atual", "hash")).thenReturn(true);
        assertThatThrownBy(() -> service.changeEmail("admin@loja.com", "admin@gmail", "atual"))
                .isInstanceOf(ApiException.class)
                .hasMessage(EmailAddresses.INVALID_MESSAGE)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(400);
        assertThat(user.getEmail()).isEqualTo("admin@loja.com");
        assertThat(user.getTokenVersion()).isEqualTo(0);
    }

    @Test
    void changeEmailWithWrongPasswordDoesNotValidateNewEmail() {
        User user = admin(1L, "admin@loja.com", 0);
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);
        assertThatThrownBy(() -> service.changeEmail("admin@loja.com", "admin@gmail", "errada"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Senha atual")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(400);
    }

    @Test
    void changePasswordEncodesAndIncrementsTokenVersion() {
        User user = admin(1L, "admin@loja.com", 4);
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("atual", "hash")).thenReturn(true);
        when(passwordEncoder.matches("novasenha", "hash")).thenReturn(false);
        when(passwordEncoder.encode("novasenha")).thenReturn("new-hash");
        service.changePassword("admin@loja.com", "atual", "novasenha");
        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        assertThat(user.getTokenVersion()).isEqualTo(5);
    }

    @Test
    void requiresCurrentPassword() {
        User user = admin(1L, "admin@loja.com", 0);
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);
        assertThatThrownBy(() -> service.changePassword("admin@loja.com", "errada", "novasenha"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Senha atual");
    }

    @Test
    void neverIdentifiesUserFromRequestedEmail() {
        when(userRepository.findByEmailIgnoreCase("admin@loja.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.changeEmail("admin@loja.com", "atacante@loja.com", "x"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(401);
    }

    private static User admin(Long id, String email, int version) {
        User user = new User();
        try {
            var field = User.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(user, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        user.setEmail(email);
        user.setPasswordHash("hash");
        user.setRole(Role.ADMIN);
        user.setEnabled(true);
        user.setTokenVersion(version);
        return user;
    }
}
