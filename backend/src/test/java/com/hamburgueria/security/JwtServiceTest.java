package com.hamburgueria.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.User;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    @Test
    void generateIncludesRoleAndTokenVersion() {
        JwtService jwtService = new JwtService("unit-test-secret-key-must-be-32chars", 3600000);
        User user = admin("admin@loja.com", 3);
        var claims = jwtService.parse(jwtService.generate(user));
        assertThat(claims.getSubject()).isEqualTo("admin@loja.com");
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
        assertThat(jwtService.tokenVersion(claims)).isEqualTo(3);
        assertThat(jwtService.getExpirationMs()).isEqualTo(3600000);
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        JwtService jwtService = new JwtService("unit-test-secret-key-must-be-32chars", 1);
        String token = jwtService.generate(admin("admin@loja.com", 0));
        Thread.sleep(20);
        assertThatThrownBy(() -> jwtService.parse(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void rejectsInsecureSecrets() {
        assertThatThrownBy(() -> JwtService.requireSecureSecret(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
        assertThatThrownBy(() -> JwtService.requireSecureSecret("short"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> JwtService.requireSecureSecret("change-me-to-a-long-random-secret-at-least-32-chars"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("insecure");
    }

    @Test
    void tokenVersionRequiresClaim() {
        JwtService jwtService = new JwtService("unit-test-secret-key-must-be-32chars", 3600000);
        io.jsonwebtoken.Claims claims = io.jsonwebtoken.Jwts.claims().subject("a@b.com").add("role", "ADMIN").build();
        assertThatThrownBy(() -> jwtService.tokenVersion(claims)).isInstanceOf(JwtException.class);
    }

    private static User admin(String email, int version) {
        User user = new User();
        user.setEmail(email);
        user.setRole(Role.ADMIN);
        user.setEnabled(true);
        user.setTokenVersion(version);
        return user;
    }
}
