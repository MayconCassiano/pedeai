package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.web.ratelimit.LoginRateLimitFilter;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminSecurityIT {

    private static final AtomicInteger IP_SEQ = new AtomicInteger(20);

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("hamburgueria")
            .withUsername("hamburgueria")
            .withPassword("hamburgueria");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    LoginRateLimitFilter loginRateLimitFilter;

    @Value("${app.jwt.secret}")
    String jwtSecret;

    @BeforeEach
    void clearLoginRateLimit() {
        loginRateLimitFilter.clear();
    }

    @AfterEach
    void restoreAdmin() {
        loginRateLimitFilter.clear();
        userRepository.findAll().stream()
                .filter(user -> !"admin@hamburgueria.local".equalsIgnoreCase(user.getEmail()))
                .forEach(userRepository::delete);
        User admin = userRepository.findByEmailIgnoreCase("admin@hamburgueria.local").orElseGet(User::new);
        admin.setEmail("admin@hamburgueria.local");
        admin.setPasswordHash(passwordEncoder.encode("admin123"));
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setTokenVersion(0);
        userRepository.save(admin);
    }

    @Test
    void loginSucceedsWithBootstrapCredentials() throws Exception {
        String token = login("admin@hamburgueria.local", "admin123", nextIp());
        assertThat(token).isNotBlank();
        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@hamburgueria.local"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void loginFailsWithGenericMessage() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", nextIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ghost@loja.com\",\"password\":\"errada\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Credenciais inválidas"));
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", nextIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@hamburgueria.local\",\"password\":\"errada\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Credenciais inválidas"));
    }

    @Test
    void adminEndpointsRejectMissingInvalidAndExpiredTokens() throws Exception {
        mockMvc.perform(get("/api/admin/account")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());

        JwtService shortLived = new JwtService(jwtSecret, 1);
        User admin = admin();
        String expired = shortLived.generate(admin);
        Thread.sleep(25);
        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminRoleIsRejected() throws Exception {
        User staff = new User();
        staff.setEmail("staff@loja.com");
        staff.setPasswordHash(passwordEncoder.encode("staffpass"));
        staff.setRole(Role.USER);
        staff.setEnabled(true);
        userRepository.save(staff);
        String token = jwtService.generate(staff);
        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", nextIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"staff@loja.com\",\"password\":\"staffpass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Credenciais inválidas"));
    }

    @Test
    void disabledUserCannotAuthenticate() throws Exception {
        User admin = admin();
        admin.setEnabled(false);
        userRepository.save(admin);
        String token = jwtService.generate(admin);
        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", nextIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@hamburgueria.local\",\"password\":\"admin123\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staleTokenVersionIsRejected() throws Exception {
        User admin = admin();
        String token = jwtService.generate(admin);
        admin.incrementTokenVersion();
        userRepository.save(admin);
        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changeEmailInvalidatesOldTokenAndIgnoresClientIdentity() throws Exception {
        String token = login("admin@hamburgueria.local", "admin123", nextIp());
        mockMvc.perform(patch("/api/admin/account/email")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"novo-admin@loja.com\",\"currentPassword\":\"admin123\",\"id\":999}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        String fresh = login("novo-admin@loja.com", "admin123", nextIp());
        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer " + fresh))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("novo-admin@loja.com"));
    }

    @Test
    void changePasswordInvalidatesOldToken() throws Exception {
        String token = login("admin@hamburgueria.local", "admin123", nextIp());
        mockMvc.perform(patch("/api/admin/account/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"admin123\",\"newPassword\":\"novaSenha1\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", nextIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@hamburgueria.local\",\"password\":\"admin123\"}"))
                .andExpect(status().isUnauthorized());
        login("admin@hamburgueria.local", "novaSenha1", nextIp());
    }

    @Test
    void changeEmailRejectsDuplicateAndWrongPassword() throws Exception {
        User other = new User();
        other.setEmail("ocupado@loja.com");
        other.setPasswordHash(passwordEncoder.encode("otherpass"));
        other.setRole(Role.USER);
        other.setEnabled(true);
        userRepository.save(other);
        String token = login("admin@hamburgueria.local", "admin123", nextIp());

        mockMvc.perform(patch("/api/admin/account/email")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ocupado@loja.com\",\"currentPassword\":\"admin123\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(patch("/api/admin/account/email")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"livre@loja.com\",\"currentPassword\":\"errada\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Senha atual incorreta"));
        mockMvc.perform(patch("/api/admin/account/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"admin123\",\"newPassword\":\"123\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/admin/account/email")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@gmail\",\"currentPassword\":\"admin123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Digite um e-mail válido."));
    }

    @Test
    void loginRejectsInvalidEmailFormatWithoutRevealingAccount() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", nextIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Digite um e-mail válido."));
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", nextIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@gmail\",\"password\":\"admin123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Digite um e-mail válido."));
    }

    @Test
    void loginIsRateLimitedByIpAndEmail() throws Exception {
        String ip = nextIp();
        String ipBody = "{\"email\":\"ghost-ip-" + ip + "@loja.com\",\"password\":\"errada\"}";
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .header("X-Forwarded-For", ip)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(ipBody))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ipBody))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("Muitas tentativas. Aguarde um momento."));

        String sharedEmail = "ghost-email-limit@loja.com";
        String emailBody = "{\"email\":\"" + sharedEmail + "\",\"password\":\"errada\"}";
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .header("X-Forwarded-For", nextIp())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(emailBody))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", nextIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emailBody))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("Muitas tentativas. Aguarde um momento."));
    }

    @Test
    void publicOrderPreflightAllowsIdempotencyKeyFromVercel() throws Exception {
        mockMvc.perform(options("/api/public/orders")
                        .header("Origin", "https://burg-test-1-0.vercel.app")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,idempotency-key"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://burg-test-1-0.vercel.app"))
                .andExpect(header().string("Access-Control-Allow-Methods", org.hamcrest.Matchers.containsString("POST")))
                .andExpect(header().string(
                        "Access-Control-Allow-Headers",
                        org.hamcrest.Matchers.containsStringIgnoringCase("Idempotency-Key")));
    }

    @Test
    void storeOpenCannotBeChangedWithoutAdminAuth() throws Exception {
        mockMvc.perform(patch("/api/admin/settings/open")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"open\":false}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/admin/settings/open")
                        .header("Authorization", "Bearer not-a-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"open\":false}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/public/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(true));
    }

    @Test
    void securityHeadersArePresentAndHstsIsOffInTests() throws Exception {
        mockMvc.perform(get("/api/public/store"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().exists("Permissions-Policy"))
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("default-src 'none'")))
                .andExpect(header().doesNotExist("Strict-Transport-Security"));
    }

    private String login(String email, String password, String ip) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(body).doesNotContain("password");
        assertThat(body).doesNotContain("hash");
        return com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build()
                .readTree(body)
                .get("token")
                .asText();
    }

    private User admin() {
        return userRepository.findByEmailIgnoreCase("admin@hamburgueria.local").orElseThrow();
    }

    private static String nextIp() {
        return "203.0.113." + IP_SEQ.getAndIncrement();
    }
}
