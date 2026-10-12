package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hamburgueria.config.AdjustableClock;
import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreMembership;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.StoreInviteRepository;
import com.hamburgueria.repository.StoreMembershipRepository;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.web.RequestStoreHolder;
import com.hamburgueria.web.ratelimit.LoginRateLimitFilter;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StoreInviteIT {

    private static final AtomicInteger IP_SEQ = new AtomicInteger(40);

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
    ObjectMapper objectMapper;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    StoreRepository storeRepository;

    @Autowired
    StoreMembershipRepository storeMembershipRepository;

    @Autowired
    StoreInviteRepository storeInviteRepository;

    @Autowired
    StoreService storeService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    AdjustableClock clock;

    @Autowired
    LoginRateLimitFilter loginRateLimitFilter;

    @AfterEach
    void cleanup() {
        RequestStoreHolder.clear();
        clock.resetToSystem();
        loginRateLimitFilter.clear();
    }

    @Test
    void onlyPlatformAdminManagesInvites() throws Exception {
        Store store = storeService.create("Convite Auth", "convite-auth");
        String platform = tokenFor(user("dono-convite@pedeai.test", Role.PLATFORM_ADMIN));
        String admin = jwtService.generate(
                userRepository.findByEmailIgnoreCase("admin@hamburgueria.local").orElseThrow());
        String storeAdmin = tokenFor(member("lojista-convite@loja.test", store));

        mockMvc.perform(get("/api/platform/stores/" + store.getId() + "/invites")
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        mockMvc.perform(get("/api/platform/stores/" + store.getId() + "/invites")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/platform/stores/" + store.getId() + "/invites")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"novo@loja.test\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/platform/stores/" + store.getId() + "/invites")
                        .header("Authorization", "Bearer " + storeAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"novo@loja.test\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/platform/stores/" + store.getId() + "/invites/1")
                        .header("Authorization", "Bearer " + storeAdmin))
                .andExpect(status().isForbidden());
        assertThat(storeInviteRepository.findByStore_IdOrderByCreatedAtDesc(store.getId())).isEmpty();
    }

    @Test
    void createStoresHashedTokenOnceAndListsWithoutSecret() throws Exception {
        Store store = storeService.create("Convite Hash", "convite-hash");
        String platform = tokenFor(user("dono-hash@pedeai.test", Role.PLATFORM_ADMIN));

        JsonNode created = createInvite(platform, store.getId(), "responsavel-hash@loja.test");
        String inviteUrl = created.get("inviteUrl").asText();
        String token = tokenFromUrl(inviteUrl);
        Long inviteId = created.get("id").asLong();

        assertThat(inviteUrl).startsWith("http://localhost:5173/convite/aceitar?token=");
        assertThat(token).isNotBlank();
        assertThat(token).isNotEqualTo(String.valueOf(inviteId));
        assertThat(token.length()).isGreaterThanOrEqualTo(40);

        String storedHash = jdbcTemplate.queryForObject(
                "select token_hash from store_invites where id = ?", String.class, inviteId);
        assertThat(storedHash).isEqualTo(StoreInviteTokens.hash(token));
        assertThat(storedHash).isNotEqualTo(token);
        assertThat(storedHash).matches("[0-9a-f]{64}");

        Integer plaintextHits = jdbcTemplate.queryForObject(
                "select count(*) from store_invites where token_hash = ?", Integer.class, token);
        assertThat(plaintextHits).isZero();

        MvcResult list = mockMvc.perform(get("/api/platform/stores/" + store.getId() + "/invites")
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("responsavel-hash@loja.test"))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].inviteUrl").doesNotExist())
                .andExpect(jsonPath("$[0].token").doesNotExist())
                .andExpect(jsonPath("$[0].tokenHash").doesNotExist())
                .andReturn();
        assertThat(list.getResponse().getContentAsString()).doesNotContain(token);
    }

    @Test
    void acceptCreatesStoreAdminOnceAndRejectsReuseExpiredAndRevoked() throws Exception {
        Store store = storeService.create("Convite Aceite", "convite-aceite");
        Store other = storeService.create("Outra Loja", "convite-outra");
        String platform = tokenFor(user("dono-aceite@pedeai.test", Role.PLATFORM_ADMIN));
        long usersBefore = userRepository.count();

        JsonNode created = createInvite(platform, store.getId(), "novo-lojista@loja.test");
        String token = tokenFromUrl(created.get("inviteUrl").asText());

        publicInvite("/api/public/invites/validate", "{\"token\":\"" + token + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.email").value("novo-lojista@loja.test"))
                .andExpect(jsonPath("$.storeName").value("Convite Aceite"));

        publicInvite(
                        "/api/public/invites/accept",
                        "{\"token\":\"" + token
                                + "\",\"password\":\"senhaForte1\",\"role\":\"ADMIN\",\"storeId\":"
                                + other.getId() + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("novo-lojista@loja.test"))
                .andExpect(jsonPath("$.storeSlug").value("convite-aceite"))
                .andExpect(jsonPath("$.createdAccount").value(true));

        User createdUser = userRepository.findByEmailIgnoreCase("novo-lojista@loja.test").orElseThrow();
        assertThat(createdUser.getRole()).isEqualTo(Role.STORE_ADMIN);
        assertThat(storeMembershipRepository.existsByStoreIdAndUserId(store.getId(), createdUser.getId())).isTrue();
        assertThat(storeMembershipRepository.existsByStoreIdAndUserId(other.getId(), createdUser.getId())).isFalse();
        assertThat(userRepository.count()).isEqualTo(usersBefore + 1);

        publicInvite("/api/public/invites/accept", "{\"token\":\"" + token + "\",\"password\":\"senhaForte1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Este convite já foi utilizado"));
        publicInvite("/api/public/invites/validate", "{\"token\":\"" + token + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("USED"))
                .andExpect(jsonPath("$.email").value(org.hamcrest.Matchers.nullValue()));

        JsonNode expiredInvite = createInvite(platform, store.getId(), "expirado@loja.test");
        String expiredToken = tokenFromUrl(expiredInvite.get("inviteUrl").asText());
        clock.fix(Instant.now().plus(8, ChronoUnit.DAYS));
        publicInvite("/api/public/invites/validate", "{\"token\":\"" + expiredToken + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.email").value(org.hamcrest.Matchers.nullValue()));
        publicInvite("/api/public/invites/accept", "{\"token\":\"" + expiredToken + "\",\"password\":\"senhaForte1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Este convite expirou"));
        assertThat(userRepository.findByEmailIgnoreCase("expirado@loja.test")).isEmpty();
        clock.resetToSystem();

        JsonNode revokedInvite = createInvite(platform, store.getId(), "revogado@loja.test");
        String revokedToken = tokenFromUrl(revokedInvite.get("inviteUrl").asText());
        mockMvc.perform(delete("/api/platform/stores/" + store.getId() + "/invites/" + revokedInvite.get("id").asLong())
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk());
        publicInvite("/api/public/invites/validate", "{\"token\":\"" + revokedToken + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));
        publicInvite("/api/public/invites/accept", "{\"token\":\"" + revokedToken + "\",\"password\":\"senhaForte1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Este convite foi revogado"));
        assertThat(userRepository.findByEmailIgnoreCase("revogado@loja.test")).isEmpty();
    }

    @Test
    void concurrentAcceptCreatesSingleMembership() throws Exception {
        Store store = storeService.create("Convite Race", "convite-race");
        String platform = tokenFor(user("dono-race@pedeai.test", Role.PLATFORM_ADMIN));
        JsonNode created = createInvite(platform, store.getId(), "race@loja.test");
        String token = tokenFromUrl(created.get("inviteUrl").asText());
        String body = "{\"token\":\"" + token + "\",\"password\":\"senhaForte1\"}";

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Integer> accept = () -> publicInvite("/api/public/invites/accept", body)
                .andReturn()
                .getResponse()
                .getStatus();
        try {
            Future<Integer> first = pool.submit(accept);
            Future<Integer> second = pool.submit(accept);
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 400);
        } finally {
            pool.shutdownNow();
        }
        assertThat(userRepository.findAll().stream().filter(u -> "race@loja.test".equals(u.getEmail())).count())
                .isEqualTo(1);
        User user = userRepository.findByEmailIgnoreCase("race@loja.test").orElseThrow();
        assertThat(storeMembershipRepository.countByStoreId(store.getId())).isEqualTo(1);
        assertThat(storeMembershipRepository.existsByStoreIdAndUserId(store.getId(), user.getId())).isTrue();
    }

    @Test
    void existingUsersAreNotRewrittenAndPrivilegedEmailsStayHidden() throws Exception {
        Store store = storeService.create("Convite Existente", "convite-existente");
        String platform = tokenFor(user("dono-existente@pedeai.test", Role.PLATFORM_ADMIN));
        User storeAdmin = user("ja-existe@loja.test", Role.STORE_ADMIN);
        String previousHash = storeAdmin.getPasswordHash();
        User privileged = user("admin-alvo@pedeai.test", Role.ADMIN);
        String privilegedHash = privileged.getPasswordHash();
        long usersBefore = userRepository.count();

        mockMvc.perform(post("/api/platform/stores/" + store.getId() + "/invites")
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin-alvo@pedeai.test\",\"role\":\"STORE_ADMIN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Não foi possível criar o convite para este e-mail."));
        assertThat(storeInviteRepository.findByStore_IdOrderByCreatedAtDesc(store.getId())).isEmpty();

        JsonNode created = createInvite(platform, store.getId(), "ja-existe@loja.test");
        String token = tokenFromUrl(created.get("inviteUrl").asText());
        publicInvite("/api/public/invites/accept", "{\"token\":\"" + token + "\",\"password\":\"unused-test-secret\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdAccount").value(false));

        User after = userRepository.findByEmailIgnoreCase("ja-existe@loja.test").orElseThrow();
        assertThat(after.getPasswordHash()).isEqualTo(previousHash);
        assertThat(after.getRole()).isEqualTo(Role.STORE_ADMIN);
        assertThat(storeMembershipRepository.existsByStoreIdAndUserId(store.getId(), after.getId())).isTrue();

        User adminAfter = userRepository.findByEmailIgnoreCase("admin-alvo@pedeai.test").orElseThrow();
        assertThat(adminAfter.getPasswordHash()).isEqualTo(privilegedHash);
        assertThat(adminAfter.getRole()).isEqualTo(Role.ADMIN);
        assertThat(storeMembershipRepository.existsByStoreIdAndUserId(store.getId(), adminAfter.getId())).isFalse();
        assertThat(userRepository.count()).isEqualTo(usersBefore);

        publicInvite("/api/public/invites/accept", "{\"token\":\"token-inventado\",\"password\":\"senhaForte1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Não foi possível aceitar o convite."));
        assertThat(userRepository.count()).isEqualTo(usersBefore);
    }

    @Test
    void invitedStoreAdminLogsIntoOwnPanelAndCannotUseGlobalApis() throws Exception {
        Store store = storeService.create("Painel Convidado", "painel-convidado");
        String platform = tokenFor(user("dono-painel@pedeai.test", Role.PLATFORM_ADMIN));
        JsonNode created = createInvite(platform, store.getId(), "painel@loja.test");
        String token = tokenFromUrl(created.get("inviteUrl").asText());
        publicInvite("/api/public/invites/accept", "{\"token\":\"" + token + "\",\"password\":\"senhaForte1\"}")
                .andExpect(status().isOk());

        String loginBody = mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.80")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"painel@loja.test\",\"password\":\"senhaForte1\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String jwt = objectMapper.readTree(loginBody).get("token").asText();

        mockMvc.perform(get("/api/admin/stores").header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("painel-convidado"));
        mockMvc.perform(get("/api/admin/stores/painel-convidado/products").header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/platform/overview").header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/products").header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/settings").header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden());

        String legacy = jwtService.generate(
                userRepository.findByEmailIgnoreCase("admin@hamburgueria.local").orElseThrow());
        mockMvc.perform(get("/api/admin/settings").header("Authorization", "Bearer " + legacy))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Hamburgueria"));
    }

    @Test
    void publicInviteEndpointsAreRateLimitedByIpWithoutBreakingLoginLimiter() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/public/invites/validate")
                            .header("X-Forwarded-For", "203.0.113.91")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"qualquer\"}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/public/invites/validate")
                        .header("X-Forwarded-For", "203.0.113.91")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"qualquer\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("Muitas tentativas. Aguarde um momento."));

        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.92")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@hamburgueria.local\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk());

        loginRateLimitFilter.clear();
        String ip = "203.0.113.93";
        String body = "{\"email\":\"ghost-invite-login@loja.test\",\"password\":\"errada\"}";
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .header("X-Forwarded-For", ip)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isTooManyRequests());
    }

    private org.springframework.test.web.servlet.ResultActions publicInvite(String path, String json)
            throws Exception {
        return mockMvc.perform(post(path)
                .header("X-Forwarded-For", nextIp())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private static String nextIp() {
        return "198.51.100." + IP_SEQ.getAndIncrement();
    }

    private JsonNode createInvite(String platformToken, Long storeId, String email) throws Exception {
        String body = mockMvc.perform(post("/api/platform/stores/" + storeId + "/invites")
                        .header("Authorization", "Bearer " + platformToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inviteUrl").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(body);
    }

    private static String tokenFromUrl(String inviteUrl) {
        int idx = inviteUrl.indexOf("token=");
        return inviteUrl.substring(idx + 6);
    }

    private User member(String email, Store store) {
        User user = user(email, Role.STORE_ADMIN);
        StoreMembership membership = new StoreMembership();
        membership.setUser(user);
        membership.setStore(store);
        storeMembershipRepository.saveAndFlush(membership);
        return user;
    }

    private User user(String email, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("unused-test-secret"));
        user.setRole(role);
        user.setEnabled(true);
        user.setTokenVersion(0);
        return userRepository.saveAndFlush(user);
    }

    private String tokenFor(User user) {
        return jwtService.generate(user);
    }
}