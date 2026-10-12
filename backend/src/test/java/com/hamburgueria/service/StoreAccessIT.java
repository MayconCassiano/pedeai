package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreMembership;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.domain.StoreStatus;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.CategoryRepository;
import com.hamburgueria.repository.ExtraRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.repository.ProductRepository;
import com.hamburgueria.repository.StoreMembershipRepository;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.repository.StoreSettingsRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.web.RequestStoreHolder;
import com.hamburgueria.web.dto.DiscountDtos;
import java.math.BigDecimal;
import java.time.LocalDate;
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
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StoreAccessIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();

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
    StoreService storeService;

    @Autowired
    StoreRepository storeRepository;

    @Autowired
    StoreSettingsRepository storeSettingsRepository;

    @Autowired
    DiscountService discountService;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    StoreMembershipRepository storeMembershipRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JwtService jwtService;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    ExtraRepository extraRepository;

    @AfterEach
    void clearRequestStore() {
        RequestStoreHolder.clear();
    }

    @Test
    void slugResolvesTheStoreAndRejectsMissingInvalidAndSuspended() throws Exception {
        OpenStore joao = openStore("João Burger", "joaoburger", "4.00");
        OpenStore closed = openStore("Loja Fechada", "loja-fechada", "1.00");
        closed.store().setStatus(StoreStatus.SUSPENDED);
        storeRepository.saveAndFlush(closed.store());

        mockMvc.perform(get("/api/public/stores/joaoburger/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("João Burger"))
                .andExpect(jsonPath("$.deliveryFee").value(4.0));
        assertThat(RequestStoreHolder.current()).isNull();

        mockMvc.perform(get("/api/public/stores/nao-existe/store"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Loja não encontrada"));
        mockMvc.perform(get("/api/public/stores/JoaoBurger/catalog"))
                .andExpect(status().isNotFound());
        for (String path : List.of("/store", "/catalog")) {
            mockMvc.perform(get("/api/public/stores/loja-fechada" + path))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Loja não encontrada"));
        }
        mockMvc.perform(post("/api/public/stores/loja-fechada/order-preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(previewJson(closed.product().getId(), null)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/public/stores/loja-fechada/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(closed.product().getId(), null, "Cliente Fechado", null)))
                .andExpect(status().isNotFound());
        assertThat(RequestStoreHolder.current()).isNull();
        assertThat(joao.store().getId()).isNotNull();
    }

    @Test
    void catalogSettingsAndDiscountsFollowTheResolvedStore() throws Exception {
        OpenStore joao = openStore("João Catálogo", "joao-catalogo", "3.50");
        OpenStore maria = openStore("Maria Pizza", "maria-pizza", "9.00");
        discountService.create(joao.store(), discount("Promo Joao"));
        discountService.create(maria.store(), discount("Promo Maria"));

        mockMvc.perform(get("/api/public/stores/joao-catalogo/catalog"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Produto joao-catalogo")))
                .andExpect(content().string(containsString("Promo Joao")))
                .andExpect(content().string(not(containsString("Produto maria-pizza"))))
                .andExpect(content().string(not(containsString("Promo Maria"))));
        mockMvc.perform(get("/api/public/stores/maria-pizza/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maria Pizza"))
                .andExpect(jsonPath("$.deliveryFee").value(9.0));
        mockMvc.perform(post("/api/public/stores/joao-catalogo/order-preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(previewJson(joao.product().getId(), null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discountName").value("Promo Joao"))
                .andExpect(jsonPath("$.discountAmount").value(2.0));
        mockMvc.perform(post("/api/public/stores/maria-pizza/order-preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(previewJson(maria.product().getId(), null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discountName").value("Promo Maria"))
                .andExpect(jsonPath("$.discountAmount").value(2.0));
        assertThat(RequestStoreHolder.current()).isNull();
    }

    @Test
    void ordersStayOnTheUrlStoreAndRejectForeignIds() throws Exception {
        OpenStore joao = openStore("João Pedidos", "joao-pedidos", "3.50");
        OpenStore maria = openStore("Maria Pedidos", "maria-pedidos", "9.00");

        String body = mockMvc.perform(post("/api/public/stores/joao-pedidos/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(joao.product().getId(), joao.extra().getId(), "Cliente Joao URL", maria.store().getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderCode").value("0001"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode saved = JSON.readTree(body);
        var order = orderRepository
                .findByStore_IdAndPublicCodeAndOrderDate(
                        joao.store().getId(), saved.get("orderCode").asText(), LocalDate.parse(saved.get("orderDate").asText()))
                .orElseThrow();
        assertThat(order.getStore().getId()).isEqualTo(joao.store().getId());
        assertThat(orderRepository.findByStore_IdAndPublicCodeAndOrderDate(
                        maria.store().getId(), saved.get("orderCode").asText(), order.getOrderDate()))
                .isEmpty();

        assertThat(order.getCustomerName()).isEqualTo("Cliente Joao URL");
        mockMvc.perform(get("/api/public/stores/joao-pedidos/orders/" + order.getOrderDate() + "/" + order.getPublicCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderCode").value(order.getPublicCode()));
        mockMvc.perform(get("/api/public/orders/" + order.getOrderDate() + "/" + order.getPublicCode()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/public/stores/joao-pedidos/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(maria.product().getId(), null, "Cliente Errado", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Produto não encontrado"));
        mockMvc.perform(post("/api/public/stores/joao-pedidos/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(joao.product().getId(), maria.extra().getId(), "Cliente Extra", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Adicional inválido"));
        assertThat(RequestStoreHolder.current()).isNull();
    }

    @Test
    void storeContextDoesNotLeakBetweenRequests() throws Exception {
        openStore("Loja A", "loja-a", "1.00");
        openStore("Loja B", "loja-b", "2.00");

        mockMvc.perform(get("/api/public/stores/loja-a/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Loja A"));
        assertThat(RequestStoreHolder.current()).isNull();

        mockMvc.perform(get("/api/public/stores/slug-invalido/store"))
                .andExpect(status().isNotFound());
        assertThat(RequestStoreHolder.current()).isNull();

        mockMvc.perform(get("/api/public/stores/loja-b/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Loja B"))
                .andExpect(jsonPath("$.deliveryFee").value(2.0));
        assertThat(RequestStoreHolder.current()).isNull();
    }

    @Test
    void storeAdminIsLimitedToMembershipsAndGlobalRolesKeepExistingAccess() throws Exception {
        OpenStore joao = openStore("Admin João", "admin-joao", "3.00");
        OpenStore maria = openStore("Admin Maria", "admin-maria", "8.00");
        String joaoToken = tokenFor(member("lojista-joao@loja.test", joao.store()));
        String platformToken = tokenFor(user("plataforma@pedeai.test", Role.PLATFORM_ADMIN));
        String adminToken = jwtService.generate(
                userRepository.findByEmailIgnoreCase("admin@hamburgueria.local").orElseThrow());

        mockMvc.perform(get("/api/admin/stores/admin-joao/products").header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Produto admin-joao")))
                .andExpect(content().string(not(containsString("Produto admin-maria"))));
        mockMvc.perform(get("/api/admin/stores/admin-maria/products").header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/admin/stores/admin-joao/products/" + maria.product().getId())
                        .header("Authorization", "Bearer " + joaoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":false}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/admin/stores/admin-joao/categories/" + maria.category().getId())
                        .header("Authorization", "Bearer " + joaoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Invadida\",\"sortOrder\":1,\"active\":true}"))
                .andExpect(status().isNotFound());
        assertStillAvailable(maria.product().getId());

        for (String path : List.of(
                "/api/admin/products",
                "/api/admin/orders",
                "/api/admin/settings",
                "/api/admin/account",
                "/api/admin/dashboard?from=2026-01-01&to=2026-01-31",
                "/api/admin/history/preview?from=2026-01-01&to=2026-01-31")) {
            mockMvc.perform(get(path).header("Authorization", "Bearer " + joaoToken))
                    .andExpect(status().isForbidden());
        }

        mockMvc.perform(patch("/api/admin/products/" + maria.product().getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":false}"))
                .andExpect(status().isNotFound());
        assertStillAvailable(maria.product().getId());
        mockMvc.perform(get("/api/admin/stores/admin-joao/settings").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/settings").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Hamburgueria"));

        mockMvc.perform(get("/api/admin/settings").header("Authorization", "Bearer " + platformToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/orders").header("Authorization", "Bearer " + platformToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/stores/admin-joao/settings").header("Authorization", "Bearer " + platformToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/stores/admin-maria/orders").header("Authorization", "Bearer " + platformToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void legacyPublicRoutesStayOnTheLegacyStore() throws Exception {
        openStore("Fora da Legada", "fora-da-legada", "6.00");
        mockMvc.perform(get("/api/public/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Hamburgueria"));
        mockMvc.perform(get("/api/public/catalog"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Classic Burger")))
                .andExpect(content().string(not(containsString("Produto fora-da-legada"))));
        ResultActions legacyOrders = mockMvc.perform(get("/api/admin/orders"));
        legacyOrders.andExpect(status().isUnauthorized());
    }

    private void assertStillAvailable(Long productId) {
        Product product = productRepository.findById(productId).orElseThrow();
        assertThat(product.isAvailable()).isTrue();
    }

    private String tokenFor(User user) {
        return jwtService.generate(user);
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

    private DiscountDtos.DiscountBody discount(String name) {
        return new DiscountDtos.DiscountBody(
                name,
                new BigDecimal("10.00"),
                com.hamburgueria.domain.DiscountValueType.PERCENT,
                com.hamburgueria.domain.DiscountScope.ORDER,
                true,
                LocalDate.of(2020, 1, 1),
                null,
                null,
                List.of());
    }

    private OpenStore openStore(String name, String slug, String fee) {
        Store store = storeService.create(name, slug);
        StoreSettings settings = new StoreSettings();
        settings.setStore(store);
        settings.setName(name);
        settings.setWhatsappE164("5581988887777");
        settings.setAddress("Rua B, 2");
        settings.setDeliveryEnabled(true);
        settings.setPickupEnabled(true);
        settings.setDeliveryFee(new BigDecimal(fee));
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
        product = productRepository.saveAndFlush(product);

        Extra extra = new Extra();
        extra.setStore(store);
        extra.setCategory(category);
        extra.setName("Extra " + slug);
        extra.setPrice(new BigDecimal("2.00"));
        extra.setAvailable(true);
        extra.setActive(true);
        extra = extraRepository.saveAndFlush(extra);
        return new OpenStore(store, category, product, extra);
    }

    private String previewJson(Long productId, Long extraId) {
        return """
                {"fulfillmentType":"PICKUP","items":[%s]}
                """.formatted(itemJson(productId, extraId));
    }

    private String orderJson(Long productId, Long extraId, String customer, Long ignoredStoreId) {
        String storeField = ignoredStoreId == null ? "" : ",\"storeId\":" + ignoredStoreId;
        return """
                {
                  "customerName": "%s",
                  "customerPhone": "11988887777",
                  "fulfillmentType": "PICKUP",
                  "paymentMethod": "PIX"%s,
                  "items": [%s]
                }
                """.formatted(customer, storeField, itemJson(productId, extraId));
    }

    private String itemJson(Long productId, Long extraId) {
        if (extraId == null) {
            return "{\"productId\":" + productId + ",\"quantity\":1}";
        }
        return "{\"productId\":" + productId + ",\"quantity\":1,\"extras\":[{\"extraId\":" + extraId + ",\"quantity\":1}]}";
    }

    private record OpenStore(Store store, Category category, Product product, Extra extra) {
    }
}
