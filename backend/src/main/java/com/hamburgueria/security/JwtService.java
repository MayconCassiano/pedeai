package com.hamburgueria.security;

import com.hamburgueria.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Set;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtService {

    static final int MIN_SECRET_LENGTH = 32;
    private static final Set<String> INSECURE_SECRETS = Set.of(
            "change-me-to-a-long-random-secret-at-least-32-chars");

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(requireSecureSecret(secret).getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    static String requireSecureSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be set in the environment");
        }
        if (secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("JWT_SECRET must have at least " + MIN_SECRET_LENGTH + " characters");
        }
        if (INSECURE_SECRETS.contains(secret)) {
            throw new IllegalStateException("JWT_SECRET uses an insecure default and must be replaced");
        }
        return secret;
    }

    public String generate(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("role", user.getRole().name())
                .claim("tokenVersion", user.getTokenVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    public int tokenVersion(Claims claims) {
        Object raw = claims.get("tokenVersion");
        if (raw instanceof Number number) {
            return number.intValue();
        }
        throw new JwtException("tokenVersion ausente");
    }

    public long getExpirationMs() {
        return expirationMs;
    }
}
