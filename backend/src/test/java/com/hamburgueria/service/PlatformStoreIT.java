package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.PaymentMethod;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreMembership;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.domain.StoreStatus;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.CategoryRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.repository.ProductRepository;
import com.hamburgueria.repository.StoreInviteRepository;
import com.hamburgueria.repository.StoreMembershipRepository;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.repository.StoreSettingsRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.web.RequestStoreHolder;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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
class PlatformStoreIT {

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
    StoreRepository storeRepository;

    @Autowired
    StoreSettingsRepository storeSettingsRepository;

    @Autowired
    StoreMembershipRepository storeMembershipRepository;

    @Autowired
    StoreInviteRepository storeInviteRepository;

    @Autowired
    StoreService storeService;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    OrderService orderService;

    @AfterEach
    void clearRequestStore() {
        RequestStoreHolder.clear();
    }

    @Test
    void onlyPlatformAdminAccessesPlatformApi() throws Exception {
        String platform = tokenFor(user("dono@pedeai.test", Role.PLATFORM_ADMIN));
        String admin = jwtService.generate(
                userRepository.findByEmailIgnoreCase("admin@hamburgueria.local").orElseThrow());
        Store store = storeService.create("Loja Lojista", "loja-lojista");
        String storeAdmin = tokenFor(member("lojista-plataforma@loja.test", store));

        mockMvc.perform(get("/api/platform/overview")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/platform/overview").header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStores").exists());
        mockMvc.perform(get("/api/platform/stores").header("Authorization", "Bearer " + storeAdmin))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/platform/stores").header("Authorization", "Bearer " + admin))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/platform/stores")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson("Não deve", "nao-deve", "558199981042", "Rua X")))
                .andExpect(status().isForbidden());
        assertThat(storeRepository.findBySlug("nao-deve")).isEmpty();

        mockMvc.perform(get("/api/admin/settings").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Hamburgueria"));
        mockMvc.perform(get("/api/admin/stores/hamburgueria/settings")
                        .header("Authorization", "Bearer " + storeAdmin))
                .andExpect(status().isNotFound());
    }

    @Test
    void listingOmitsSecretsAndCreateKeepsStoresIsolated() throws Exception {
        String platform = tokenFor(user("cadastro@pedeai.test", Role.PLATFORM_ADMIN));
        long storesBefore = storeRepository.count();
        long settingsBefore = storeSettingsRepository.count();

        String createdBody = mockMvc.perform(post("/api/platform/stores")
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson("João Central", "joao-central", "5581988881111", "Rua A, 10")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.legacy").value(false))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.tradeName").value("João Central"))
                .andExpect(jsonPath("$.ownerEmail").value("responsavel@joao-central.test"))
                .andExpect(jsonPath("$.inviteUrl").value(org.hamcrest.Matchers.startsWith(
                        "http://localhost:5173/convite/aceitar?token=")))
                .andExpect(jsonPath("$.catalogUrl").value("http://localhost:5173/loja/joao-central"))
                .andExpect(content().string(not(containsString("password"))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        int tokenStart = createdBody.indexOf("token=") + "token=".length();
        String inviteToken = createdBody.substring(tokenStart, createdBody.indexOf('"', tokenStart));
        assertThat(inviteToken).isNotBlank();

        Store created = storeRepository.findBySlug("joao-central").orElseThrow();
        StoreSettings settings = storeSettingsRepository.findByStore_Id(created.getId()).orElseThrow();
        assertThat(created.isLegacy()).isFalse();
        assertThat(settings.getName()).isEqualTo("João Central");
        assertThat(settings.isOpen()).isFalse();
        assertThat(settings.isPickupEnabled()).isTrue();
        assertThat(settings.isDeliveryEnabled()).isFalse();
        assertThat(settings.getWhatsappE164()).isEqualTo("5581988881111");

        mockMvc.perform(post("/api/platform/stores")
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson("Duplicada", "joao-central", "5581988882222", "Rua B")))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/platform/stores")
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson("Incompleta", "incompleta-central", "123", "Rua C")))
                .andExpect(status().isBadRequest());
        assertThat(storeRepository.findBySlug("incompleta-central")).isEmpty();
        assertThat(storeRepository.count()).isEqualTo(storesBefore + 1);
        assertThat(storeSettingsRepository.count()).isEqualTo(settingsBefore + 1);

        String listed = mockMvc.perform(get("/api/platform/stores")
                        .param("q", "joao-central")
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].slug").value("joao-central"))
                .andExpect(jsonPath("$.items[0].adminCount").value(0))
                .andExpect(jsonPath("$.items[0].inviteUrl").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(listed.toLowerCase()).doesNotContain("password", "passwordhash", "secret", "eyj", inviteToken);
        String detail = mockMvc.perform(get("/api/platform/stores/" + created.getId())
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inviteUrl").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(detail).doesNotContain(inviteToken);
        mockMvc.perform(get("/api/platform/stores/" + created.getId() + "/invites")
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("responsavel@joao-central.test"))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].inviteUrl").doesNotExist())
                .andExpect(content().string(not(containsString(inviteToken))));
    }

    @Test
    void failedInviteRollsBackTheStoreAndPublicLinkStaysIsolated() throws Exception {
        String platform = tokenFor(user("convite-loja@pedeai.test", Role.PLATFORM_ADMIN));
        Store other = storeService.create("Outra Loja", "outra-loja-isolamento");
        String storeAdmin = tokenFor(member("lojista-isolamento@loja.test", other));
        long storesBefore = storeRepository.count();
        long invitesBefore = storeInviteRepository.count();

        mockMvc.perform(post("/api/platform/stores")
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(
                                "Loja Sem Convite",
                                "loja-sem-convite",
                                "5581988883333",
                                "Rua Sem Convite",
                                "admin@hamburgueria.local")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Não foi possível criar o convite para este e-mail."));
        assertThat(storeRepository.findBySlug("loja-sem-convite")).isEmpty();
        assertThat(storeRepository.count()).isEqualTo(storesBefore);
        assertThat(storeInviteRepository.count()).isEqualTo(invitesBefore);

        mockMvc.perform(post("/api/platform/stores")
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson("Sem E-mail", "sem-email-loja", "5581988884444", "Rua D", "")))
                .andExpect(status().isBadRequest());
        assertThat(storeRepository.findBySlug("sem-email-loja")).isEmpty();

        String body = mockMvc.perform(post("/api/platform/stores")
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson("Loja Link", "loja-link-publico", "5581988885555", "Rua E")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.catalogUrl").value("http://localhost:5173/loja/loja-link-publico"))
                .andExpect(jsonPath("$.inviteUrl").value(org.hamcrest.Matchers.containsString("/convite/aceitar?token=")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(body).doesNotContain("/loja/outra-loja-isolamento");

        mockMvc.perform(get("/api/public/stores/loja-link-publico/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(false));
        mockMvc.perform(get("/api/public/stores/loja-que-nao-existe/store")).andExpect(status().isNotFound());
        Store linked = storeRepository.findBySlug("loja-link-publico").orElseThrow();
        mockMvc.perform(get("/api/admin/stores/loja-link-publico/settings")
                        .header("Authorization", "Bearer " + storeAdmin))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/platform/stores/" + linked.getId() + "/invites")
                        .header("Authorization", "Bearer " + storeAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"outro@loja.test\"}"))
                .andExpect(status().isForbidden());
        assertThat(storeInviteRepository.findByStore_IdOrderByCreatedAtDesc(linked.getId())).hasSize(1);
    }

    @Test
    void editStatusAndMembersStayOnTheChosenStore() throws Exception {
        String platform = tokenFor(user("gestao@pedeai.test", Role.PLATFORM_ADMIN));
        Store joao = readyStore("Edição João", "edicao-joao");
        Store maria = readyStore("Edição Maria", "edicao-maria");
        User onlyJoao = member("so-joao@loja.test", joao);
        User both = member("os-dois@loja.test", joao);
        link(both, maria);
        String joaoToken = tokenFor(onlyJoao);
        Order order = place(joao, joaoProduct(joao));

        mockMvc.perform(patch("/api/platform/stores/" + joao.getId())
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tradeName\":\"João Editado\",\"slug\":\"edicao-joao\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tradeName").value("João Editado"));
        assertThat(storeRepository.findById(maria.getId()).orElseThrow().getTradeName()).isEqualTo("Edição Maria");

        Store legacy = storeRepository.findByLegacyTrue().orElseThrow();
        mockMvc.perform(patch("/api/platform/stores/" + legacy.getId())
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tradeName\":\"Hamburgueria\",\"slug\":\"outro-slug\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O slug da loja legada não pode ser alterado"));

        mockMvc.perform(post("/api/platform/stores/" + joao.getId() + "/suspend")
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
        mockMvc.perform(get("/api/public/stores/edicao-joao/store"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/stores/edicao-maria/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Edição Maria"));
        assertThat(productRepository.findByStore_IdOrderBySortOrderAscIdAsc(joao.getId())).isNotEmpty();
        assertThat(orderRepository.findById(order.getId())).isPresent();
        assertThat(storeMembershipRepository.countByStoreId(joao.getId())).isEqualTo(2);

        mockMvc.perform(get("/api/admin/stores/edicao-joao/products").header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Produto edicao-joao")));
        mockMvc.perform(get("/api/admin/stores/edicao-maria/products").header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/platform/stores/" + joao.getId() + "/activate")
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(get("/api/public/stores/edicao-joao/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Edição João"));
        assertThat(storeRepository.findById(joao.getId()).orElseThrow().getTradeName()).isEqualTo("João Editado");

        mockMvc.perform(get("/api/platform/stores/" + joao.getId() + "/members")
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("so-joao@loja.test")))
                .andExpect(content().string(not(containsString("password"))));

        mockMvc.perform(post("/api/platform/stores/" + maria.getId() + "/members")
                        .header("Authorization", "Bearer " + platform)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@hamburgueria.local\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Somente administradores de loja podem ser vinculados"));

        mockMvc.perform(delete("/api/platform/stores/" + joao.getId() + "/members/" + onlyJoao.getId())
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(PlatformStoreService.LAST_MEMBERSHIP_MESSAGE));
        assertThat(storeMembershipRepository.existsByStoreIdAndUserId(joao.getId(), onlyJoao.getId())).isTrue();

        mockMvc.perform(delete("/api/platform/stores/" + joao.getId() + "/members/" + onlyJoao.getId())
                        .param("confirmLastMembership", "true")
                        .header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk());
        assertThat(storeMembershipRepository.existsByStoreIdAndUserId(joao.getId(), onlyJoao.getId())).isFalse();
        assertThat(storeMembershipRepository.existsByStoreIdAndUserId(joao.getId(), both.getId())).isTrue();
        assertThat(storeMembershipRepository.existsByStoreIdAndUserId(maria.getId(), both.getId())).isTrue();
        assertThat(userRepository.findById(onlyJoao.getId()).orElseThrow().getRole()).isEqualTo(Role.STORE_ADMIN);
        assertThat(userRepository.findByEmailIgnoreCase("admin@hamburgueria.local").orElseThrow().getRole())
                .isEqualTo(Role.ADMIN);
    }

    private Product joaoProduct(Store store) {
        return productRepository.findByStore_IdOrderBySortOrderAscIdAsc(store.getId()).getFirst();
    }

    private Order place(Store store, Product product) {
        PublicCreateOrderRequest request = new PublicCreateOrderRequest();
        request.setCustomerName("Cliente");
        request.setCustomerPhone("11988887777");
        request.setFulfillmentType(FulfillmentType.PICKUP);
        request.setPaymentMethod(PaymentMethod.PIX);
        PublicCreateOrderRequest.Item item = new PublicCreateOrderRequest.Item();
        item.setProductId(product.getId());
        item.setQuantity(1);
        request.setItems(List.of(item));
        var response = orderService.createForStore(store, UUID.randomUUID().toString(), request);
        return orderService.getByPublicCodeAndDate(store, response.getOrderDate(), response.getOrderCode());
    }

    private Store readyStore(String name, String slug) {
        Store store = storeService.create(name, slug);
        StoreSettings settings = new StoreSettings();
        settings.setStore(store);
        settings.setName(name);
        settings.setWhatsappE164("5581988887777");
        settings.setAddress("Rua B, 2");
        settings.setDeliveryEnabled(true);
        settings.setPickupEnabled(true);
        settings.setDeliveryFee(new BigDecimal("3.00"));
        settings.setMinOrderAmount(BigDecimal.ZERO);
        settings.setHoursText("18h–23h");
        settings.setOpen(true);
        storeSettingsRepository.saveAndFlush(settings);

        Category category = new Category();
        category.setStore(store);
        category.setName("Categoria " + slug);
        category.setSortOrder(1);
        category.setActive(true);
        category = categoryRepository.saveAndFlush(category);

        Product product = new Product();
        product.setStore(store);
        product.setCategory(category);
        product.setName("Produto " + slug);
        product.setDescription("desc");
        product.setPrice(new BigDecimal("20.00"));
        product.setAvailable(true);
        product.setSortOrder(1);
        productRepository.saveAndFlush(product);
        return store;
    }

    private void link(User user, Store store) {
        StoreMembership membership = new StoreMembership();
        membership.setUser(user);
        membership.setStore(store);
        storeMembershipRepository.saveAndFlush(membership);
    }

    private User member(String email, Store store) {
        User user = user(email, Role.STORE_ADMIN);
        link(user, store);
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

    private static String createJson(String name, String slug, String whatsapp, String address) {
        return createJson(name, slug, whatsapp, address, "responsavel@" + slug + ".test");
    }

    private static String createJson(String name, String slug, String whatsapp, String address, String ownerEmail) {
        return """
                {"tradeName":"%s","slug":"%s","whatsappE164":"%s","address":"%s","ownerEmail":"%s"}
                """.formatted(name, slug, whatsapp, address, ownerEmail);
    }
}