package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hamburgueria.config.AdjustableClock;
import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Discount;
import com.hamburgueria.domain.DiscountScope;
import com.hamburgueria.domain.DiscountValueType;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.PaymentMethod;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreMembership;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.domain.StoreStatus;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.CategoryRepository;
import com.hamburgueria.repository.DiscountRepository;
import com.hamburgueria.repository.ExtraRepository;
import com.hamburgueria.repository.OrderIdempotencyRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.repository.ProductRepository;
import com.hamburgueria.repository.StoreMembershipRepository;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.repository.StoreSettingsRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.DiscountDtos;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import com.hamburgueria.web.dto.PublicOrderResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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
class MultiStoreIsolationIT {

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
    StoreService storeService;

    @Autowired
    StoreRepository storeRepository;

    @Autowired
    StoreSettingsRepository storeSettingsRepository;

    @Autowired
    StoreSettingsService storeSettingsService;

    @Autowired
    StoreMembershipRepository storeMembershipRepository;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    ExtraRepository extraRepository;

    @Autowired
    DiscountRepository discountRepository;

    @Autowired
    DiscountService discountService;

    @Autowired
    OrderService orderService;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    OrderIdempotencyRepository idempotencyRepository;

    @Autowired
    CatalogAdminService catalogAdminService;

    @Autowired
    PublicCatalogService publicCatalogService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JwtService jwtService;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    AdjustableClock clock;

    @Autowired
    ZoneId zoneId;

    @AfterEach
    void resetClock() {
        clock.resetToSystem();
    }

    @Test
    void slugCannotBeDuplicated() {
        storeService.create("João Burger", "joaoburger");
        assertThatThrownBy(() -> storeService.create("Outra", "joaoburger"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(409);

        Store duplicate = new Store();
        duplicate.setTradeName("Direto");
        duplicate.setSlug("joaoburger");
        duplicate.setStatus(StoreStatus.ACTIVE);
        duplicate.setLegacy(false);
        assertThatThrownBy(() -> storeRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void settingsAndOrdersStayInsideTheAddressedStore() {
        Store legacy = storeRepository.findByLegacyTrue().orElseThrow();
        OpenStore other = openStore("João Burger", "joao-burger");
        var legacySettings = storeSettingsService.get();
        storeSettingsService.update(
                "Hamburgueria",
                legacySettings.getWhatsappE164(),
                legacySettings.getAddress(),
                true,
                true,
                new BigDecimal("8.00"),
                BigDecimal.ZERO,
                legacySettings.getHoursText(),
                legacySettings.getInstagramUrl());
        storeSettingsService.setOpen(true);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT store_id FROM store_settings WHERE name = 'Hamburgueria'", Long.class))
                .isEqualTo(legacy.getId());
        assertThat(storeSettingsService.getForStore(other.store().getId()).getName()).isEqualTo("João Burger");
        assertThat(storeSettingsService.getForStore(other.store().getId()).getDeliveryFee())
                .isEqualByComparingTo("3.50");
        assertThat(storeSettingsService.get().getDeliveryFee()).isEqualByComparingTo("8.00");

        Product legacyProduct = catalogAdminService.createProduct(
                burgersId(), "Legacy Isolado", "desc", new BigDecimal("20.00"), 3);
        PublicOrderResponse legacyOrder = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), delivery(legacyProduct.getId()));
        PublicOrderResponse otherOrder = orderService.createForStore(
                other.store(), UUID.randomUUID().toString(), delivery(other.product().getId()));

        assertThat(legacyOrder.getDeliveryFee()).isEqualByComparingTo("8.00");
        assertThat(otherOrder.getDeliveryFee()).isEqualByComparingTo("3.50");
        assertThat(legacyOrder.getMessage()).contains("Hamburgueria");
        assertThat(otherOrder.getMessage()).contains("João Burger");
        assertThat(otherOrder.getWhatsappUrl()).contains("5581988887777");
        assertThat(legacyOrder.getWhatsappUrl()).doesNotContain("5581988887777");
    }

    @Test
    void manipulatedIdsCannotUseAnotherStoresCatalog() {
        OpenStore other = openStore("Açaí da Esquina", "acai-da-esquina");
        Product legacyProduct = catalogAdminService.createProduct(
                burgersId(), "Legacy Catalogo", "desc", new BigDecimal("20.00"), 4);

        assertThat(publicCatalogService.catalog().categories().stream()
                .flatMap(category -> category.products().stream())
                .map(product -> product.name()))
                .doesNotContain(other.product().getName());
        assertThat(catalogAdminService.products().stream().map(Product::getId))
                .doesNotContain(other.product().getId());
        assertThatThrownBy(() -> catalogAdminService.setAvailable(other.product().getId(), false))
                .isInstanceOf(ApiException.class)
                .hasMessage("Produto não encontrado");
        assertThat(productRepository.findById(other.product().getId()).orElseThrow().isAvailable()).isTrue();

        assertThatThrownBy(() -> orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(other.product().getId(), 1)))
                .isInstanceOf(ApiException.class)
                .hasMessage("Produto não encontrado");
        assertThatThrownBy(() -> orderService.createForStore(
                other.store(), UUID.randomUUID().toString(), pickup(legacyProduct.getId(), 1)))
                .isInstanceOf(ApiException.class)
                .hasMessage("Produto não encontrado");

        PublicCreateOrderRequest mixed = pickup(legacyProduct.getId(), 1);
        PublicCreateOrderRequest.ExtraQty extraQty = new PublicCreateOrderRequest.ExtraQty();
        extraQty.setExtraId(other.extra().getId());
        extraQty.setQuantity(1);
        mixed.getItems().getFirst().setExtras(List.of(extraQty));
        assertThatThrownBy(() -> orderService.createFromPublicRequest(UUID.randomUUID().toString(), mixed))
                .isInstanceOf(ApiException.class)
                .hasMessage("Adicional inválido");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO product_extras (product_id, extra_id) VALUES (?, ?)",
                legacyProduct.getId(),
                other.extra().getId()))
                .hasMessageContaining("same store");
    }

    @Test
    void sequencesAndIdempotencyKeysAreIndependentPerStore() {
        LocalDate day = LocalDate.of(2095, 4, 4);
        clock.fix(ZonedDateTime.of(day, LocalTime.NOON, zoneId).toInstant());
        OpenStore other = openStore("Sequência Burger", "sequencia-burger");
        Product legacyProduct = catalogAdminService.createProduct(
                burgersId(), "Legacy Seq", "desc", new BigDecimal("20.00"), 5);
        String key = UUID.randomUUID().toString();

        PublicOrderResponse legacyOrder = orderService.createFromPublicRequest(key, pickup(legacyProduct.getId(), 1));
        PublicOrderResponse otherOrder = orderService.createForStore(other.store(), key, pickup(other.product().getId(), 1));
        PublicOrderResponse replay = orderService.createFromPublicRequest(key, pickup(legacyProduct.getId(), 1));

        assertThat(legacyOrder.getOrderCode()).isEqualTo("0001");
        assertThat(otherOrder.getOrderCode()).isEqualTo("0001");
        assertThat(replay.getOrderCode()).isEqualTo("0001");
        assertThat(replay.getMessage()).isEqualTo(legacyOrder.getMessage());
        Long legacyId = storeRepository.findByLegacyTrue().orElseThrow().getId();
        var legacyRow = orderRepository.findByStore_IdAndPublicCodeAndOrderDate(legacyId, "0001", day)
                .orElseThrow();
        var otherRow = orderRepository.findByStore_IdAndPublicCodeAndOrderDate(other.store().getId(), "0001", day)
                .orElseThrow();
        assertThat(legacyRow.getId()).isNotEqualTo(otherRow.getId());
        assertThat(idempotencyRepository.findByStoreIdAndIdempotencyKey(legacyId, key)).isPresent();
        assertThat(idempotencyRepository.findByStoreIdAndIdempotencyKey(other.store().getId(), key)).isPresent();
        assertThat(orderRepository.findByPublicCodeAndOrderDate("0001", day).orElseThrow().getId())
                .isEqualTo(legacyRow.getId());
    }

    @Test
    void storeAdminCannotReachGlobalAdminResources() throws Exception {
        OpenStore other = openStore("Loja do Lojista", "loja-do-lojista");
        User storeAdmin = new User();
        storeAdmin.setEmail("lojista@loja.test");
        storeAdmin.setPasswordHash(passwordEncoder.encode("store-admin-test-pass"));
        storeAdmin.setRole(Role.STORE_ADMIN);
        storeAdmin.setEnabled(true);
        storeAdmin.setTokenVersion(0);
        userRepository.saveAndFlush(storeAdmin);
        StoreMembership membership = new StoreMembership();
        membership.setUser(storeAdmin);
        membership.setStore(other.store());
        storeMembershipRepository.saveAndFlush(membership);

        User orphan = new User();
        orphan.setEmail("sem-loja@loja.test");
        orphan.setPasswordHash(passwordEncoder.encode("store-admin-test-pass"));
        orphan.setRole(Role.STORE_ADMIN);
        orphan.setEnabled(true);
        orphan.setTokenVersion(0);
        userRepository.saveAndFlush(orphan);

        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.40")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"sem-loja@loja.test\",\"password\":\"store-admin-test-pass\"}"))
                .andExpect(status().isUnauthorized());

        String body = mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.41")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"lojista@loja.test\",\"password\":\"store-admin-test-pass\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(body).doesNotContain("password");
        String token = com.fasterxml.jackson.databind.json.JsonMapper.builder().build().readTree(body).get("token").asText();
        var claims = jwtService.parse(token);
        assertThat(claims.get("storeId")).isNull();
        assertThat(claims.get("store_id")).isNull();
        assertThat(claims.get("role", String.class)).isEqualTo("STORE_ADMIN");

        mockMvc.perform(get("/api/admin/settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/orders").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/account").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        String adminToken = jwtService.generate(
                userRepository.findByEmailIgnoreCase("admin@hamburgueria.local").orElseThrow());
        mockMvc.perform(get("/api/admin/settings").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.store").doesNotExist());
    }

    @Test
    void existingDiscountAndClosedStoreRulesStayOnTheLegacyStore() {
        OpenStore other = openStore("Desconto Alheio", "desconto-alheio");
        discountService.create(new DiscountDtos.DiscountBody(
                "Dez",
                new BigDecimal("10.00"),
                DiscountValueType.PERCENT,
                DiscountScope.ORDER,
                true,
                LocalDate.of(2020, 1, 1),
                null,
                null,
                List.of()));
        Discount foreign = new Discount();
        foreign.setStore(other.store());
        foreign.setName("Metade");
        foreign.setValue(new BigDecimal("50.00"));
        foreign.setValueType(DiscountValueType.PERCENT);
        foreign.setScope(DiscountScope.ORDER);
        foreign.setActive(true);
        foreign.setStartsOn(LocalDate.of(2020, 1, 1));
        discountRepository.saveAndFlush(foreign);

        Product legacyProduct = catalogAdminService.createProduct(
                burgersId(), "Legacy Desconto", "desc", new BigDecimal("20.00"), 6);
        PublicOrderResponse order = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(legacyProduct.getId(), 1));
        assertThat(order.getDiscountName()).isEqualTo("Dez");
        assertThat(order.getDiscountAmount()).isEqualByComparingTo("2.00");
        assertThat(order.getTotal()).isEqualByComparingTo("18.00");

        storeSettingsService.setOpen(false);
        try {
            assertThatThrownBy(() -> orderService.createFromPublicRequest(
                    UUID.randomUUID().toString(), pickup(legacyProduct.getId(), 1)))
                    .isInstanceOf(ApiException.class)
                    .hasMessage(StoreSettingsService.CLOSED_MESSAGE);
        } finally {
            storeSettingsService.setOpen(true);
        }
    }

    private Long burgersId() {
        return catalogAdminService.categories().stream()
                .filter(category -> "Burgers".equals(category.getName()))
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private OpenStore openStore(String name, String slug) {
        Store store = storeService.create(name, slug);
        StoreSettings settings = new StoreSettings();
        settings.setStore(store);
        settings.setName(name);
        settings.setWhatsappE164("5581988887777");
        settings.setAddress("Rua B, 2");
        settings.setDeliveryEnabled(true);
        settings.setPickupEnabled(true);
        settings.setDeliveryFee(new BigDecimal("3.50"));
        settings.setMinOrderAmount(BigDecimal.ZERO);
        settings.setHoursText("18h–23h");
        settings.setOpen(true);
        storeSettingsRepository.saveAndFlush(settings);

        Category category = new Category();
        category.setStore(store);
        category.setName("Categoria " + slug);
        category.setSortOrder(1);
        category.setActive(true);
        categoryRepository.saveAndFlush(category);

        Product product = new Product();
        product.setStore(store);
        product.setCategory(category);
        product.setName("Produto " + slug);
        product.setDescription("desc");
        product.setPrice(new BigDecimal("20.00"));
        product.setAvailable(true);
        product.setSortOrder(1);
        productRepository.saveAndFlush(product);

        Extra extra = new Extra();
        extra.setStore(store);
        extra.setCategory(category);
        extra.setName("Extra " + slug);
        extra.setPrice(new BigDecimal("2.00"));
        extra.setAvailable(true);
        extra.setActive(true);
        extraRepository.saveAndFlush(extra);
        return new OpenStore(store, product, extra);
    }

    private PublicCreateOrderRequest pickup(Long productId, int quantity) {
        PublicCreateOrderRequest request = new PublicCreateOrderRequest();
        request.setCustomerName("Cliente");
        request.setCustomerPhone("11988887777");
        request.setFulfillmentType(FulfillmentType.PICKUP);
        request.setPaymentMethod(PaymentMethod.PIX);
        PublicCreateOrderRequest.Item item = new PublicCreateOrderRequest.Item();
        item.setProductId(productId);
        item.setQuantity(quantity);
        request.setItems(List.of(item));
        return request;
    }

    private PublicCreateOrderRequest delivery(Long productId) {
        PublicCreateOrderRequest request = pickup(productId, 1);
        request.setFulfillmentType(FulfillmentType.DELIVERY);
        PublicCreateOrderRequest.Address address = new PublicCreateOrderRequest.Address();
        address.setStreet("Rua A");
        address.setNumber("10");
        address.setNeighborhood("Centro");
        address.setCity("Recife");
        request.setAddress(address);
        return request;
    }

    private record OpenStore(Store store, Product product, Extra extra) {
    }
}
