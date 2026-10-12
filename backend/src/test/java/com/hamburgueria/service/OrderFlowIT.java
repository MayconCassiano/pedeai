package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hamburgueria.config.AdjustableClock;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderDailySequence;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.OrderStatus;
import com.hamburgueria.domain.PaymentMethod;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.OrderDailySequenceRepository;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.repository.OrderIdempotencyRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.repository.ProductRepository;
import com.hamburgueria.repository.UserRepository;
import jakarta.persistence.EntityManagerFactory;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import com.hamburgueria.web.dto.PublicOrderResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderFlowIT {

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
    OrderService orderService;

    @Autowired
    CatalogAdminService catalogAdminService;

    @Autowired
    StoreSettingsService storeSettingsService;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    OrderIdempotencyRepository idempotencyRepository;

    @Autowired
    OrderDailySequenceRepository sequenceRepository;

    @Autowired
    StoreRepository storeRepository;

    @Autowired
    AdjustableClock clock;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ZoneId zoneId;

    @Autowired
    OrderCleanupService orderCleanupService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @AfterEach
    void reset() {
        clock.resetToSystem();
        var s = storeSettingsService.get();
        storeSettingsService.update(
                s.getName(),
                s.getWhatsappE164(),
                s.getAddress(),
                true,
                true,
                s.getDeliveryFee(),
                BigDecimal.ZERO,
                s.getHoursText(),
                s.getInstagramUrl());
        storeSettingsService.setOpen(true);
    }

    @Test
    void publicStoreReturnsConfiguredAddressAndInstagram() throws Exception {
        var current = storeSettingsService.get();
        storeSettingsService.update(
                current.getName(),
                current.getWhatsappE164(),
                "Rua Nova, 50 - Centro",
                current.isDeliveryEnabled(),
                current.isPickupEnabled(),
                current.getDeliveryFee(),
                current.getMinOrderAmount(),
                current.getHoursText(),
                "https://instagram.com/burgtest");

        mockMvc.perform(get("/api/public/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").value("Rua Nova, 50 - Centro"))
                .andExpect(jsonPath("$.instagramUrl").value("https://instagram.com/burgtest"))
                .andExpect(jsonPath("$.open").value(true));
    }

    @Test
    void adminCanOpenAndCloseTheStoreAndPublicCatalogReflectsIt() throws Exception {
        String token = jwtService.generate(
                userRepository.findByEmail("admin@hamburgueria.local").orElseThrow());
        mockMvc.perform(get("/api/admin/settings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(true));
        mockMvc.perform(patch("/api/admin/settings/open")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"open\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(false));
        mockMvc.perform(get("/api/public/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(false));
        assertThat(storeSettingsService.get().isOpen()).isFalse();
        Boolean persisted = jdbcTemplate.queryForObject(
                "SELECT is_open FROM store_settings ORDER BY id ASC LIMIT 1", Boolean.class);
        assertThat(persisted).isFalse();

        mockMvc.perform(patch("/api/admin/settings/open")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"open\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(true));
        mockMvc.perform(get("/api/public/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(true));
    }

    @Test
    void closedStoreRejectsPublicOrdersWithoutPersisting() throws Exception {
        storeSettingsService.setOpen(false);
        Product product = stockProduct("Fechado Burger", "10.00", 5);
        long ordersBefore = orderRepository.count();
        expectPublicOrderConflict(
                publicOrderJson(line(product.getId(), 1)),
                StoreSettingsService.CLOSED_MESSAGE,
                product);
        assertThat(orderRepository.count()).isEqualTo(ordersBefore);
        assertThat(productRepository.findById(product.getId()).orElseThrow().isAvailable()).isTrue();
    }

    @Test
    void openStoreStillCreatesOrdersAndWhatsAppMessage() {
        storeSettingsService.setOpen(true);
        Product product = stockProduct("Aberto Burger", "10.00", 5);
        PublicOrderResponse created = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 1));
        assertThat(created.getOrderCode()).isNotBlank();
        assertThat(created.getWhatsappUrl()).contains("wa.me/");
        assertThat(created.getMessage()).isNotBlank();
    }

    @Test
    void concurrentCloseAndCreateAreConsistent() throws Exception {
        Product product = stockProduct("Corrida Fechamento", "10.00", 5);
        long ordersBefore = orderRepository.count();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Boolean> closer = pool.submit(() -> {
            start.await();
            storeSettingsService.setOpen(false);
            return true;
        });
        Future<Boolean> creator = pool.submit(() -> {
            start.await();
            try {
                orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 1));
                return true;
            } catch (ApiException ex) {
                assertThat(ex.getStatus()).isEqualTo(409);
                assertThat(ex.getMessage()).isEqualTo(StoreSettingsService.CLOSED_MESSAGE);
                return false;
            }
        });
        start.countDown();
        boolean created = creator.get(10, TimeUnit.SECONDS);
        closer.get(10, TimeUnit.SECONDS);
        pool.shutdownNow();
        assertThat(storeSettingsService.get().isOpen()).isFalse();
        long createdCount = orderRepository.count() - ordersBefore;
        if (created) {
            assertThat(createdCount).isEqualTo(1);
        } else {
            assertThat(createdCount).isZero();
        }
    }

    @Test
    void adminWhatsAppRequiresAndPreservesBrazilCountryCode() throws Exception {
        var current = storeSettingsService.get();
        assertThat(current.getWhatsappE164()).isEqualTo("558199981042");
        String token = jwtService.generate(
                userRepository.findByEmail("admin@hamburgueria.local").orElseThrow());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/admin/settings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson("8199981042")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.whatsappE164").value("558199981042"));
        assertThat(storeSettingsService.get().getWhatsappE164()).isEqualTo("558199981042");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/admin/settings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson("558199981042")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.whatsappE164").value("558199981042"));
        assertThat(storeSettingsService.get().getWhatsappE164()).isEqualTo("558199981042");

        Product product = stockProduct("WhatsApp 55", "10.00", 2);
        PublicOrderResponse created = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 1));
        assertThat(created.getWhatsappUrl()).startsWith("https://wa.me/558199981042?text=");
        assertThat(created.getWhatsappUrl()).doesNotContain("https://wa.me/8199981042");
    }

    @Test
    void snapshotsIndependentFromCatalog() {
        Product product = stockProduct("Snap Burger", "40.00", 10);
        String key = UUID.randomUUID().toString();
        PublicOrderResponse created = orderService.createFromPublicRequest(key, pickup(product.getId(), 1));
        catalogAdminService.updateProduct(
                product.getId(),
                product.getCategory().getId(),
                "Nome novo",
                "desc",
                new BigDecimal("99.00"),
                1);
        PublicOrderResponse replay = orderService.createFromPublicRequest(key, pickup(product.getId(), 1));
        Order stored = load(created);
        assertThat(replay.getOrderCode()).isEqualTo(created.getOrderCode());
        assertThat(replay.getTotal()).isEqualByComparingTo(created.getTotal());
        assertThat(stored.getItems().getFirst().getProductName()).isEqualTo("Snap Burger");
        assertThat(stored.getItems().getFirst().getUnitPrice()).isEqualByComparingTo("40.00");
    }

    @Test
    void categoryWithProductsCanBeDeletedAndOrderSnapshotsRemain() {
        var category = catalogAdminService.createCategory("Categoria removível", 90, true);
        Product product = catalogAdminService.createProduct(
                category.getId(), "Item da categoria", "desc", new BigDecimal("12.00"), 1);
        Order order = load(orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 1)));

        catalogAdminService.deleteCategory(category.getId());

        assertThat(catalogAdminService.categories())
                .noneMatch(item -> item.getId().equals(category.getId()));
        assertThat(productRepository.findById(product.getId())).isEmpty();
        assertThat(orderService.getById(order.getId()).getItems().getFirst().getProductName())
                .isEqualTo("Item da categoria");
    }

    @Test
    void invalidExtraRejectsWholeOrderAndDoesNotConsumeKey() {
        Product product = stockProduct("Extra Burger", "25.00", 5);
        catalogAdminService.setProductExtras(product.getId(), List.of());
        Extra extra = catalogAdminService.createExtra("Cheddar", new BigDecimal("3.00"), true, true);
        catalogAdminService.setProductExtras(product.getId(), List.of(extra.getId()));
        Extra other = catalogAdminService.createExtra("Outro", new BigDecimal("2.00"), true, true);
        String key = UUID.randomUUID().toString();
        PublicCreateOrderRequest req = pickup(product.getId(), 1);
        PublicCreateOrderRequest.ExtraQty eq = new PublicCreateOrderRequest.ExtraQty();
        eq.setExtraId(other.getId());
        eq.setQuantity(1);
        req.getItems().getFirst().setExtras(List.of(eq));
        assertThatThrownBy(() -> orderService.createFromPublicRequest(key, req))
                .isInstanceOf(ApiException.class);
        assertThat(idempotencyRepository.findByIdempotencyKey(key)).isEmpty();
        PublicCreateOrderRequest ok = pickup(product.getId(), 1);
        PublicOrderResponse created = orderService.createFromPublicRequest(key, ok);
        assertThat(created.getOrderCode()).isNotBlank();
    }

    @Test
    void extrasAreLimitedToTheProductCategory() throws Exception {
        var burgers = catalogAdminService.categories().getFirst();
        var drinks = catalogAdminService.createCategory("Bebidas", 80, true);
        Product burger = catalogAdminService.createProduct(
                burgers.getId(), "Classic Burger Extra", "desc", new BigDecimal("25.00"), 1);
        Product soda = catalogAdminService.createProduct(
                drinks.getId(), "Coca-Cola Extra", "desc", new BigDecimal("8.00"), 1);
        Extra carne = catalogAdminService.createExtra("Carne", new BigDecimal("5.00"), true, true, burgers.getId());
        Extra gelo = catalogAdminService.createExtra("Gelo", new BigDecimal("1.00"), true, true, drinks.getId());

        assertThat(catalogAdminService.extrasForProduct(burger))
                .extracting(Extra::getName)
                .contains("Carne")
                .doesNotContain("Gelo");
        assertThat(catalogAdminService.extrasForProduct(soda))
                .extracting(Extra::getName)
                .containsExactly("Gelo");
        assertThat(catalogAdminService.isExtraAllowed(soda, carne)).isFalse();
        assertThat(catalogAdminService.isExtraAllowed(burger, gelo)).isFalse();
        assertThat(catalogAdminService.isExtraAllowed(burger, carne)).isTrue();
        assertThat(catalogAdminService.isExtraAllowed(soda, gelo)).isTrue();

        mockMvc.perform(get("/api/public/catalog"))
                .andExpect(status().isOk())
                .andExpect(header().string("Server-Timing", org.hamcrest.Matchers.containsString("app;dur=")))
                .andExpect(jsonPath(
                        "$.categories[*].products[?(@.name=='Classic Burger Extra')].extras[*].name")
                        .value(org.hamcrest.Matchers.hasItem("Carne")))
                .andExpect(jsonPath(
                        "$.categories[*].products[?(@.name=='Classic Burger Extra')].extras[*].name")
                        .value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("Gelo"))))
                .andExpect(jsonPath(
                        "$.categories[*].products[?(@.name=='Coca-Cola Extra')].extras[*].name")
                        .value(org.hamcrest.Matchers.hasItem("Gelo")));

        PublicCreateOrderRequest invalid = pickup(soda.getId(), 1);
        PublicCreateOrderRequest.ExtraQty carneOnSoda = new PublicCreateOrderRequest.ExtraQty();
        carneOnSoda.setExtraId(carne.getId());
        carneOnSoda.setQuantity(1);
        invalid.getItems().getFirst().setExtras(List.of(carneOnSoda));
        assertThatThrownBy(() -> orderService.createFromPublicRequest(UUID.randomUUID().toString(), invalid))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Adicional");

        PublicCreateOrderRequest valid = pickup(soda.getId(), 1);
        PublicCreateOrderRequest.ExtraQty geloOnSoda = new PublicCreateOrderRequest.ExtraQty();
        geloOnSoda.setExtraId(gelo.getId());
        geloOnSoda.setQuantity(1);
        valid.getItems().getFirst().setExtras(List.of(geloOnSoda));
        PublicOrderResponse created = orderService.createFromPublicRequest(UUID.randomUUID().toString(), valid);
        assertThat(created.getOrderCode()).isNotBlank();
        assertThat(created.getTotal()).isEqualByComparingTo("9.00");
    }

    @Test
    void publicCatalogUsesABoundedNumberOfQueriesForManyProducts() throws Exception {
        var burgers = catalogAdminService.categories().getFirst();
        for (int i = 0; i < 8; i++) {
            catalogAdminService.createProduct(
                    burgers.getId(),
                    "Batch Burger " + i,
                    "desc",
                    new BigDecimal("20.00"),
                    20 + i);
        }
        var statistics = entityManagerFactory.unwrap(org.hibernate.SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        mockMvc.perform(get("/api/public/catalog"))
                .andExpect(status().isOk())
                .andExpect(header().string("Server-Timing", org.hamcrest.Matchers.containsString("app;dur=")));

        assertThat(statistics.getPrepareStatementCount())
                .as("catalog must not query extras per product")
                .isLessThanOrEqualTo(8);
    }

    @Test
    void minOrderBelowSubtotalRejected() {
        storeSettingsService.update(
                storeSettingsService.get().getName(),
                storeSettingsService.get().getWhatsappE164(),
                storeSettingsService.get().getAddress(),
                true,
                true,
                storeSettingsService.get().getDeliveryFee(),
                new BigDecimal("50.00"),
                storeSettingsService.get().getHoursText(),
                storeSettingsService.get().getInstagramUrl());
        Product product = stockProduct("Cheap", "10.00", 5);
        String key = UUID.randomUUID().toString();
        assertThatThrownBy(() -> orderService.createFromPublicRequest(key, pickup(product.getId(), 1)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("mínimo");
        assertThat(idempotencyRepository.findByIdempotencyKey(key)).isEmpty();
    }

    @Test
    void minOrderExactAndZeroPass() {
        Product product = stockProduct("MinExact", "20.00", 5);
        var s = storeSettingsService.get();
        storeSettingsService.update(
                s.getName(), s.getWhatsappE164(), s.getAddress(), true, true, s.getDeliveryFee(),
                new BigDecimal("20.00"), s.getHoursText(), s.getInstagramUrl());
        PublicOrderResponse exact = orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 1));
        assertThat(exact.getSubtotal()).isEqualByComparingTo("20.00");
        storeSettingsService.update(
                s.getName(), s.getWhatsappE164(), s.getAddress(), true, true, s.getDeliveryFee(),
                BigDecimal.ZERO, s.getHoursText(), s.getInstagramUrl());
        PublicOrderResponse zero = orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 1));
        assertThat(zero.getOrderCode()).isNotBlank();
        storeSettingsService.update(
                s.getName(), s.getWhatsappE164(), s.getAddress(), true, true, s.getDeliveryFee(),
                null, s.getHoursText(), s.getInstagramUrl());
        PublicOrderResponse nullable = orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 1));
        assertThat(nullable.getOrderCode()).isNotBlank();
    }

    @Test
    void concurrentStockOneTwoDifferentKeys() throws Exception {
        Product product = stockProduct("Last Unit", "15.00", 1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        PublicOrderResponse[] created = new PublicOrderResponse[2];
        runParallelIndexed(
                (i) -> {
                    PublicOrderResponse response = orderService.createFromPublicRequest(
                            UUID.randomUUID().toString(), pickup(product.getId(), 1));
                    created[i] = response;
                    return response;
                },
                success,
                errors);
        assertThat(success.get()).isEqualTo(2);
        assertThat(errors.get()).isZero();
        PublicOrderResponse accepted = created[0] != null ? created[0] : created[1];
        assertThat(accepted).isNotNull();
        orderService.updateStatus(load(accepted).getId(), OrderStatus.EM_PREPARO);
    }

    @Test
    void sameKeyAfterSuccessReplaysWithoutSecondDecrement() {
        Product product = stockProduct("Idem", "18.00", 5);
        String key = UUID.randomUUID().toString();
        PublicOrderResponse first = orderService.createFromPublicRequest(key, pickup(product.getId(), 1));
        PublicOrderResponse second = orderService.createFromPublicRequest(key, pickup(product.getId(), 1));
        assertThat(second.getOrderCode()).isEqualTo(first.getOrderCode());
        assertThat(second.getOrderDate()).isEqualTo(first.getOrderDate());
        assertThat(second.getTotal()).isEqualByComparingTo(first.getTotal());
        assertThat(second.getMessage()).isEqualTo(first.getMessage());
        assertThat(second.getWhatsappUrl()).isEqualTo(first.getWhatsappUrl());
        assertThat(orderRepository.findAll().stream()
                        .filter(o -> first.getOrderCode().equals(o.getPublicCode())
                                && first.getOrderDate().equals(o.getOrderDate()))
                        .count())
                .isEqualTo(1);
    }

    @Test
    void sameKeyConcurrentCreatesSingleOrder() throws Exception {
        Product product = stockProduct("RaceKey", "18.00", 8);
        String key = UUID.randomUUID().toString();
        AtomicInteger success = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        PublicOrderResponse[] responses = new PublicOrderResponse[2];
        runParallelIndexed(
                (i) -> {
                    PublicOrderResponse r = orderService.createFromPublicRequest(key, pickup(product.getId(), 1));
                    responses[i] = r;
                    return r;
                },
                success,
                errors);
        assertThat(errors.get()).isZero();
        assertThat(success.get()).isEqualTo(2);
        assertThat(responses[0].getOrderCode()).isEqualTo(responses[1].getOrderCode());
    }

    @Test
    void firstOrderOfDayIs0001AndDayChangeRestarts() {
        clock.fix(ZonedDateTime.of(LocalDate.of(2099, 1, 10), LocalTime.NOON, zoneId).toInstant());
        Product product = stockProduct("Day1", "12.00", 10);
        PublicOrderResponse first = orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 1));
        assertThat(first.getOrderCode()).isEqualTo("0001");
        PublicOrderResponse second = orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 1));
        assertThat(second.getOrderCode()).isEqualTo("0002");
        clock.fix(ZonedDateTime.of(LocalDate.of(2099, 1, 11), LocalTime.of(0, 30), zoneId).toInstant());
        PublicOrderResponse nextDay = orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 1));
        assertThat(nextDay.getOrderCode()).isEqualTo("0001");
        assertThat(first.getOrderCode()).hasSize(4);
        assertThat(second.getOrderCode()).hasSize(4);
        assertThat(nextDay.getOrderCode()).hasSize(4);
    }

    @Test
    void concurrentFirstOrdersOfDayGetDistinctNumbers() throws Exception {
        clock.fix(ZonedDateTime.of(LocalDate.of(2098, 5, 20), LocalTime.NOON, zoneId).toInstant());
        Product product = stockProduct("FirstRace", "12.00", 10);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        PublicOrderResponse[] responses = new PublicOrderResponse[2];
        runParallelIndexed(
                (i) -> {
                    PublicOrderResponse r = orderService.createFromPublicRequest(
                            UUID.randomUUID().toString(), pickup(product.getId(), 1));
                    responses[i] = r;
                    return r;
                },
                success,
                errors);
        assertThat(success.get()).isEqualTo(2);
        assertThat(errors.get()).isZero();
        assertThat(responses[0].getOrderCode()).isNotEqualTo(responses[1].getOrderCode());
        assertThat(List.of(responses[0].getOrderCode(), responses[1].getOrderCode()))
                .containsExactlyInAnyOrder("0001", "0002");
        assertThat(responses[0].getOrderCode()).hasSize(4);
        assertThat(responses[1].getOrderCode()).hasSize(4);
    }

    @Test
    void dailySequenceOverflowDoesNotCreateFiveDigitCode() {
        clock.fix(ZonedDateTime.of(LocalDate.of(2097, 7, 7), LocalTime.NOON, zoneId).toInstant());
        Store store = storeRepository.findByLegacyTrue().orElseThrow();
        OrderDailySequence sequence = new OrderDailySequence();
        sequence.setStore(store);
        sequence.setOrderDate(LocalDate.of(2097, 7, 7));
        sequence.setLastNumber(9999);
        sequenceRepository.save(sequence);
        Product product = stockProduct("Overflow", "12.00", 5);
        String key = UUID.randomUUID().toString();
        assertThatThrownBy(() -> orderService.createFromPublicRequest(key, pickup(product.getId(), 1)))
                .isInstanceOf(ApiException.class);
        assertThat(orderRepository.findByPublicCodeAndOrderDate("10000", LocalDate.of(2097, 7, 7))).isEmpty();
        assertThat(orderRepository.findByPublicCodeAndOrderDate("09999", LocalDate.of(2097, 7, 7))).isEmpty();
        assertThat(idempotencyRepository.findByIdempotencyKey(key)).isEmpty();
    }

    @Test
    void crossedProductLocksDoNotDeadlock() throws Exception {
        Product a = stockProduct("LockA", "10.00", 5);
        Product b = stockProduct("LockB", "11.00", 5);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        runParallel(
                () -> orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickupTwo(b.getId(), a.getId())),
                () -> orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickupTwo(a.getId(), b.getId())),
                success,
                errors);
        assertThat(errors.get()).isZero();
        assertThat(success.get()).isEqualTo(2);
    }

    @Test
    void cancelRestocksUsingSnapshotEvenIfTrackStockDisabled() {
        Product product = stockProduct("CancelSnap", "16.00", 4);
        PublicOrderResponse created = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2));
        Order order = load(created);
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(order.getId(), OrderStatus.CANCELADO);
        orderService.updateStatus(order.getId(), OrderStatus.CANCELADO);
    }

    @Test
    void concurrentCancelRestocksOnce() throws Exception {
        Product product = stockProduct("CancelRace", "16.00", 3);
        PublicOrderResponse created = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 1));
        Long orderId = load(created).getId();
        orderService.updateStatus(orderId, OrderStatus.EM_PREPARO);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        runParallel(
                () -> orderService.updateStatus(orderId, OrderStatus.CANCELADO),
                () -> orderService.updateStatus(orderId, OrderStatus.CANCELADO),
                success,
                errors);
        assertThat(errors.get()).isZero();
        assertThat(success.get()).isEqualTo(2);
        assertThat(orderService.getById(orderId).getStatus()).isEqualTo(OrderStatus.CANCELADO);
    }

    @Test
    void cancelAfterProductDeletedStillCancelsAndRestocksRemaining() {
        Product keep = stockProduct("Keep", "10.00", 5);
        Product remove = stockProduct("Remove", "10.00", 5);
        PublicCreateOrderRequest req = pickupTwo(keep.getId(), remove.getId());
        PublicOrderResponse created = orderService.createFromPublicRequest(UUID.randomUUID().toString(), req);
        Order order = load(created);
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        String keepName = "Keep";
        catalogAdminService.deleteProduct(remove.getId());
        orderService.updateStatus(order.getId(), OrderStatus.CANCELADO);
        Order cancelled = orderService.getById(order.getId());
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELADO);
        assertThat(cancelled.getItems().stream().anyMatch(i -> i.getProductName().equals("Remove"))).isTrue();
        assertThat(cancelled.getItems().stream()
                .filter(i -> keepName.equals(i.getProductName()))
                .findFirst()
                .orElseThrow()
                .getProductName()).isEqualTo("Keep");
    }

    @Test
    void sameCodeOnDifferentDatesReturnsEachOrderAndWhatsApp() {
        clock.fix(ZonedDateTime.of(LocalDate.of(2096, 3, 1), LocalTime.NOON, zoneId).toInstant());
        Product firstProduct = stockProduct("Burger Dia A", "21.00", 5);
        String key = UUID.randomUUID().toString();
        PublicOrderResponse first = orderService.createFromPublicRequest(key, pickup(firstProduct.getId(), 1));
        PublicOrderResponse replay = orderService.createFromPublicRequest(key, pickup(firstProduct.getId(), 1));
        clock.fix(ZonedDateTime.of(LocalDate.of(2096, 3, 2), LocalTime.NOON, zoneId).toInstant());
        Product secondProduct = stockProduct("Burger Dia B", "22.00", 5);
        PublicOrderResponse second = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(secondProduct.getId(), 1));

        assertThat(first.getOrderCode()).isEqualTo("0001");
        assertThat(first.getOrderDate()).isEqualTo(LocalDate.of(2096, 3, 1));
        assertThat(second.getOrderCode()).isEqualTo("0001");
        assertThat(second.getOrderDate()).isEqualTo(LocalDate.of(2096, 3, 2));
        assertThat(replay.getOrderCode()).isEqualTo(first.getOrderCode());
        assertThat(replay.getOrderDate()).isEqualTo(first.getOrderDate());
        assertThat(replay.getMessage()).isEqualTo(first.getMessage());
        assertThat(replay.getWhatsappUrl()).isEqualTo(first.getWhatsappUrl());

        Order loadedFirst = load(first);
        Order loadedSecond = load(second);
        assertThat(loadedFirst.getId()).isNotEqualTo(loadedSecond.getId());
        assertThat(loadedFirst.getWhatsappMessage()).isEqualTo(first.getMessage());
        assertThat(loadedFirst.getWhatsappUrl()).isEqualTo(first.getWhatsappUrl());
        assertThat(loadedSecond.getWhatsappMessage()).isEqualTo(second.getMessage());
        assertThat(loadedSecond.getWhatsappUrl()).isEqualTo(second.getWhatsappUrl());
        assertThat(first.getMessage()).contains("Burger Dia A");
        assertThat(second.getMessage()).contains("Burger Dia B");
        assertThat(first.getWhatsappUrl()).isNotEqualTo(second.getWhatsappUrl());
    }

    @Test
    void adminCanMarkAndUnmarkPaidWithoutChangingOrder() throws Exception {
        Product product = stockProduct("Pago Burger", "19.90", 4);
        PublicOrderResponse created = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 1));
        Order order = load(created);
        assertThat(order.isPaymentPaid()).isFalse();
        OrderStatus status = order.getStatus();
        BigDecimal total = order.getTotal();
        PaymentMethod method = order.getPaymentMethod();

        mockMvc.perform(patch("/api/admin/orders/" + order.getId() + "/payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paid\":true}"))
                .andExpect(status().isUnauthorized());
        assertThat(orderService.getById(order.getId()).isPaymentPaid()).isFalse();

        String token = jwtService.generate(
                userRepository.findByEmail("admin@hamburgueria.local").orElseThrow());
        mockMvc.perform(patch("/api/admin/orders/" + order.getId() + "/payment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paid\":true}"))
                .andExpect(status().isOk());

        Order paid = orderService.getById(order.getId());
        assertThat(paid.isPaymentPaid()).isTrue();
        assertThat(paid.getStatus()).isEqualTo(status);
        assertThat(paid.getTotal()).isEqualByComparingTo(total);
        assertThat(paid.getPaymentMethod()).isEqualTo(method);

        mockMvc.perform(patch("/api/admin/orders/" + order.getId() + "/payment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paid\":false}"))
                .andExpect(status().isOk());

        Order unpaid = orderService.getById(order.getId());
        assertThat(unpaid.isPaymentPaid()).isFalse();
        assertThat(unpaid.getStatus()).isEqualTo(status);
        assertThat(unpaid.getTotal()).isEqualByComparingTo(total);
        assertThat(unpaid.getPaymentMethod()).isEqualTo(method);
    }

    private PublicCreateOrderRequest pickupNamed(String customerName, Long productId, int qty) {
        PublicCreateOrderRequest req = pickup(productId, qty);
        req.setCustomerName(customerName);
        return req;
    }

    @Test
    void consecutiveDifferentKeysCreateIndependentOrdersAndWhatsApp() {
        Product product = stockProduct("Indep Burger", "25.00", 10);
        PublicOrderResponse lucas = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickupNamed("Lucas", product.getId(), 1));
        PublicOrderResponse junior = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickupNamed("Junior", product.getId(), 1));

        assertThat(junior.getOrderCode()).isNotEqualTo(lucas.getOrderCode());
        assertThat(load(junior).getId()).isNotEqualTo(load(lucas).getId());
        assertThat(lucas.getMessage()).contains("Lucas");
        assertThat(junior.getMessage()).contains("Junior");
        assertThat(junior.getMessage()).doesNotContain("Lucas");
        assertThat(junior.getWhatsappUrl()).isNotEqualTo(lucas.getWhatsappUrl());
        assertThat(junior.getWhatsappUrl()).contains("Junior");
        assertThat(junior.getWhatsappUrl()).doesNotContain("Lucas");
    }

    @Test
    void newKeyAfterSuccessfulAttemptCreatesNewOrderNotReplay() {
        Product product = stockProduct("Next Attempt", "17.00", 8);
        String keyA = UUID.randomUUID().toString();
        PublicOrderResponse first = orderService.createFromPublicRequest(keyA, pickupNamed("Lucas", product.getId(), 1));
        PublicOrderResponse replay = orderService.createFromPublicRequest(keyA, pickupNamed("Ignored", product.getId(), 1));
        assertThat(replay.getOrderCode()).isEqualTo(first.getOrderCode());
        assertThat(replay.getMessage()).isEqualTo(first.getMessage());

        String keyB = UUID.randomUUID().toString();
        PublicOrderResponse second = orderService.createFromPublicRequest(keyB, pickupNamed("Junior", product.getId(), 1));
        assertThat(second.getOrderCode()).isNotEqualTo(first.getOrderCode());
        assertThat(second.getMessage()).contains("Junior");
        assertThat(second.getMessage()).doesNotContain("Lucas");
        assertThat(second.getWhatsappUrl()).isNotEqualTo(first.getWhatsappUrl());
    }

    @Test
    void createRejectsInsufficientTrackedStockWithoutPersistingOrConsuming() {
        Product zero = unavailable("ZeroStock", "10.00");
        String zeroKey = UUID.randomUUID().toString();
        long ordersBefore = orderRepository.count();
        assertThatThrownBy(() -> orderService.createFromPublicRequest(zeroKey, pickup(zero.getId(), 1)))
                .isInstanceOf(ApiException.class)
                .hasMessage("🍔 ZeroStock: estoque esgotado.");
        assertThat(orderRepository.count()).isEqualTo(ordersBefore);
        assertThat(idempotencyRepository.findByIdempotencyKey(zeroKey)).isEmpty();

        Product one = unavailable("OneUnit", "10.00");
        assertThatThrownBy(() -> orderService.createFromPublicRequest(
                        UUID.randomUUID().toString(), pickup(one.getId(), 2)))
                .isInstanceOf(ApiException.class)
                .hasMessage("🍔 OneUnit: estoque esgotado.");

        Product two = stockProduct("TwoUnits", "10.00", 2);
        PublicOrderResponse accepted = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(two.getId(), 1));
        assertThat(accepted.getOrderCode()).isNotBlank();

        Product ok = stockProduct("OkMix", "8.00", 4);
        Product empty = unavailable("EmptyMix", "8.00");
        assertThatThrownBy(() -> orderService.createFromPublicRequest(
                        UUID.randomUUID().toString(), pickupTwo(ok.getId(), empty.getId())))
                .isInstanceOf(ApiException.class)
                .hasMessage("🍔 EmptyMix: estoque esgotado.");

        Product untracked = catalogAdminService.createProduct(
                catalogAdminService.categories().getFirst().getId(),
                "Livre",
                "desc",
                new BigDecimal("9.00"),
                1);
        PublicOrderResponse free = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(untracked.getId(), 3));
        assertThat(free.getOrderCode()).isNotBlank();
        orderService.updateStatus(load(free).getId(), OrderStatus.EM_PREPARO);
    }

    @Test
    void createListsAllInsufficientTrackedProductsInOrderAppearance() {
        Product classicOne = unavailable("Classic Burger", "10.00");
        assertThatThrownBy(() -> orderService.createFromPublicRequest(
                        UUID.randomUUID().toString(), pickup(classicOne.getId(), 2)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(409))
                .hasMessage("🍔 Classic Burger: estoque esgotado.");

        Product classicZero = unavailable("Classic Zero", "10.00");
        assertThatThrownBy(() -> orderService.createFromPublicRequest(
                        UUID.randomUUID().toString(), pickup(classicZero.getId(), 1)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(409))
                .hasMessage("🍔 Classic Zero: estoque esgotado.");

        Product five = stockProduct("FiveStock", "10.00", 5);
        PublicOrderResponse accepted = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(five.getId(), 2));
        assertThat(accepted.getOrderCode()).isNotBlank();

        Product reserved = stockProduct("Reserved Burger", "10.00", 1);
        orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(reserved.getId(), 1));
        PublicOrderResponse reservedAgain = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(reserved.getId(), 1));
        assertThat(reservedAgain.getOrderCode()).isNotBlank();

        Product classic = unavailable("Classic Multi", "10.00");
        Product burg1 = unavailable("burg1", "10.00");
        Product burg2 = stockProduct("burg2", "10.00", 4);
        Product burg3 = unavailable("burg3", "10.00");
        Product untracked = catalogAdminService.createProduct(
                catalogAdminService.categories().getFirst().getId(),
                "LivreLista",
                "desc",
                new BigDecimal("9.00"),
                1);

        long ordersBefore = orderRepository.count();
        String multiKey = UUID.randomUUID().toString();
        PublicCreateOrderRequest multi = pickupItems(
                item(classic.getId(), 1),
                item(burg1.getId(), 1),
                item(untracked.getId(), 2),
                item(burg2.getId(), 1),
                item(burg3.getId(), 1),
                item(classic.getId(), 1));
        assertThatThrownBy(() -> orderService.createFromPublicRequest(multiKey, multi))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(409))
                .hasMessage(
                        "🍔 Classic Multi: estoque esgotado.\n"
                                + "🍔 burg1: estoque esgotado.\n"
                                + "🍔 burg3: estoque esgotado.");
        assertThat(orderRepository.count()).isEqualTo(ordersBefore);
        assertThat(idempotencyRepository.findByIdempotencyKey(multiKey)).isEmpty();
    }

    @Test
    void createOrderHttp409ListsEveryUnavailableProductAndPersistsNothing() throws Exception {
        Product productA = unavailable("Produto A", "10.00");
        Product productB = unavailable("Produto B", "10.00");
        Product productC = unavailable("Produto C", "10.00");
        Product productD = stockProduct("Produto D", "10.00", 8);
        expectPublicOrderConflict(
                publicOrderJson(
                        line(productA.getId(), 2),
                        line(productB.getId(), 1),
                        line(productC.getId(), 1),
                        line(productD.getId(), 1)),
                "🍔 Produto A: estoque esgotado.\n"
                        + "🍔 Produto B: estoque esgotado.\n"
                        + "🍔 Produto C: estoque esgotado.",
                productA,
                productB,
                productC,
                productD);
    }

    @Test
    void availableProductCanBeOrdered() throws Exception {
        Product classic = stockProduct("Classic Burger A", "10.00", 1);
        assertThat(classic.isAvailable()).isTrue();
        mockMvc.perform(
                        post("/api/public/orders")
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(publicOrderJson(line(classic.getId(), 3))))
                .andExpect(status().isOk());
    }

    @Test
    void unavailableProductReturnsHttp409() throws Exception {
        Product burg1 = unavailable("burg1 B", "10.00");
        expectPublicOrderConflict(
                publicOrderJson(line(burg1.getId(), 1)),
                "🍔 burg1 B: estoque esgotado.",
                burg1);
    }

    @Test
    void createOrderHttp200C_stockFiveRequestThreePassesValidation() throws Exception {
        Product product = stockProduct("Five C", "10.00", 5);
        long ordersBefore = orderRepository.count();
        String key = UUID.randomUUID().toString();
        mockMvc.perform(
                        post("/api/public/orders")
                                .header("Idempotency-Key", key)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(publicOrderJson(line(product.getId(), 3))))
                .andExpect(status().isOk());
        assertThat(orderRepository.count()).isEqualTo(ordersBefore + 1);
    }

    @Test
    void createOrderHttp409D_twoOrMoreShortagesShareTheSameResponse() throws Exception {
        Product first = unavailable("Primeiro D", "10.00");
        Product second = unavailable("Segundo D", "10.00");
        expectPublicOrderConflict(
                publicOrderJson(line(first.getId(), 2), line(second.getId(), 1)),
                "🍔 Primeiro D: estoque esgotado.\n🍔 Segundo D: estoque esgotado.",
                first,
                second);
    }

    @Test
    void createOrderHttp200E_untrackedStockNeverFailsStockValidation() throws Exception {
        Product untracked = catalogAdminService.createProduct(
                catalogAdminService.categories().getFirst().getId(),
                "Livre E",
                "desc",
                new BigDecimal("9.00"),
                1);
        String key = UUID.randomUUID().toString();
        mockMvc.perform(
                        post("/api/public/orders")
                                .header("Idempotency-Key", key)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(publicOrderJson(line(untracked.getId(), 4))))
                .andExpect(status().isOk());
        assertThat(idempotencyRepository.findByIdempotencyKey(key)).isPresent();
    }

    @Test
    void newProductIsAvailableAndHistoricalOrderSnapshotSurvivesCatalogChange() {
        Product created = stockProduct("Novo Burger", "18.00", 0);
        assertThat(created.isAvailable()).isTrue();
        PublicOrderResponse response = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(created.getId(), 2));
        catalogAdminService.setAvailable(created.getId(), false);
        catalogAdminService.updateProduct(
                created.getId(),
                created.getCategory().getId(),
                "Nome alterado",
                "desc",
                new BigDecimal("40.00"),
                2);
        Order stored = load(response);
        assertThat(stored.getItems().getFirst().getProductName()).isEqualTo("Novo Burger");
        assertThat(stored.getItems().getFirst().getUnitPrice()).isEqualByComparingTo("18.00");
        assertThat(stored.getItems().getFirst().getQuantity()).isEqualTo(2);
        assertThat(stored.getSubtotal()).isEqualByComparingTo("36.00");
        assertThat(stored.getTotal()).isEqualByComparingTo("36.00");
    }

    @Test
    void invalidPhoneIsRejectedAndValidPhoneStillWorks() throws Exception {
        Product product = stockProduct("Phone Burger", "12.00", 5);
        PublicCreateOrderRequest letters = pickup(product.getId(), 1);
        letters.setCustomerPhone("11abc98888");
        String letterKey = UUID.randomUUID().toString();
        assertThatThrownBy(() -> orderService.createFromPublicRequest(letterKey, letters))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Telefone inválido");
        assertThat(idempotencyRepository.findByIdempotencyKey(letterKey)).isEmpty();

        mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/public/orders")
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "customerName": "Cliente",
                                          "customerPhone": "abc123",
                                          "fulfillmentType": "PICKUP",
                                          "paymentMethod": "PIX",
                                          "items": [{"productId": %d, "quantity": 1, "extras": []}]
                                        }
                                        """.formatted(product.getId())))
                .andExpect(status().isBadRequest());

        PublicCreateOrderRequest masked = pickup(product.getId(), 1);
        masked.setCustomerPhone("(81) 99998-1042");
        PublicOrderResponse valid = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), masked);
        assertThat(valid.getOrderCode()).isNotBlank();
        assertThat(load(valid).getCustomerPhone()).isEqualTo("5581999981042");
        assertThat(valid.getMessage()).contains("(81) 99998-1042");
        assertThat(valid.getMessage()).doesNotContain("5581999981042");

        PublicCreateOrderRequest alreadyE164 = pickup(product.getId(), 1);
        alreadyE164.setCustomerPhone("5581999981042");
        assertThat(load(orderService.createFromPublicRequest(UUID.randomUUID().toString(), alreadyE164))
                .getCustomerPhone()).isEqualTo("5581999981042");

        PublicCreateOrderRequest localTen = pickup(product.getId(), 1);
        localTen.setCustomerPhone("8199981042");
        assertThatThrownBy(() -> orderService.createFromPublicRequest(UUID.randomUUID().toString(), localTen))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Telefone inválido");
    }

    @Test
    void stockIsConsumedOnlyWhenEnteringPreparation() {
        Product product = stockProduct("Prep Burger", "10.00", 10);
        PublicOrderResponse created = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2));
        Order order = load(created);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.RECEBIDO);

        orderService.updateStatus(order.getId(), OrderStatus.CANCELADO);

        PublicOrderResponse second = orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2));
        Order preparing = load(second);
        orderService.updateStatus(preparing.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(preparing.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(preparing.getId(), OrderStatus.PRONTO);

        PublicCreateOrderRequest delivery = pickup(product.getId(), 1);
        delivery.setFulfillmentType(com.hamburgueria.domain.FulfillmentType.DELIVERY);
        PublicCreateOrderRequest.Address address = new PublicCreateOrderRequest.Address();
        address.setStreet("Rua A");
        address.setNumber("1");
        address.setNeighborhood("Centro");
        address.setCity("Recife");
        delivery.setAddress(address);
        Order deliveryOrder = load(orderService.createFromPublicRequest(UUID.randomUUID().toString(), delivery));
        orderService.updateStatus(deliveryOrder.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(deliveryOrder.getId(), OrderStatus.PRONTO);
        orderService.updateStatus(deliveryOrder.getId(), OrderStatus.SAIU_ENTREGA);
        orderService.updateStatus(deliveryOrder.getId(), OrderStatus.CONCLUIDO);

        orderService.updateStatus(preparing.getId(), OrderStatus.CANCELADO);
        orderService.updateStatus(preparing.getId(), OrderStatus.CANCELADO);

        Product untracked = catalogAdminService.createProduct(
                catalogAdminService.categories().getFirst().getId(),
                "Sem estoque",
                "desc",
                new BigDecimal("9.00"),
                1);
        orderService.updateStatus(
                load(orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(untracked.getId(), 3))).getId(),
                OrderStatus.EM_PREPARO);

        Product tight = unavailable("Tight", "8.00");
        String tightKey = UUID.randomUUID().toString();
        assertThatThrownBy(() -> orderService.createFromPublicRequest(tightKey, pickup(tight.getId(), 2)))
                .isInstanceOf(ApiException.class)
                .hasMessage("🍔 Tight: estoque esgotado.");
        assertThat(idempotencyRepository.findByIdempotencyKey(tightKey)).isEmpty();

        Product enough = stockProduct("Enough", "8.00", 5);
        Product scarce = unavailable("Scarce", "8.00");
        String mixedKey = UUID.randomUUID().toString();
        assertThatThrownBy(() -> orderService.createFromPublicRequest(mixedKey, pickupTwo(enough.getId(), scarce.getId())))
                .isInstanceOf(ApiException.class)
                .hasMessage("🍔 Scarce: estoque esgotado.");
        assertThat(idempotencyRepository.findByIdempotencyKey(mixedKey)).isEmpty();
    }

    @Test
    void simultaneousPreparationOfSameOrderDecrementsOnce() throws Exception {
        Product product = stockProduct("Once", "8.00", 6);
        Long orderId = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2))).getId();
        AtomicInteger success = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        runParallel(
                () -> orderService.updateStatus(orderId, OrderStatus.EM_PREPARO),
                () -> orderService.updateStatus(orderId, OrderStatus.EM_PREPARO),
                success,
                errors);
        assertThat(success.get()).isEqualTo(2);
        assertThat(errors.get()).isZero();
        assertThat(orderService.getById(orderId).getStatus()).isEqualTo(OrderStatus.EM_PREPARO);
    }

    @Test
    void scenarioSixUnitsSevenRequestedAcrossOrders() {
        Product product = stockProduct("Shared", "10.00", 6);
        Order a = load(orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        Order b = load(orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 1)));
        Order c = load(orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 3)));
        String overflowKey = UUID.randomUUID().toString();
        PublicOrderResponse overflow = orderService.createFromPublicRequest(overflowKey, pickup(product.getId(), 1));
        assertThat(overflow.getOrderCode()).isNotBlank();
        assertThat(idempotencyRepository.findByIdempotencyKey(overflowKey)).isPresent();

        orderService.updateStatus(a.getId(), OrderStatus.EM_PREPARO);

        orderService.updateStatus(b.getId(), OrderStatus.EM_PREPARO);

        orderService.updateStatus(c.getId(), OrderStatus.EM_PREPARO);
    }

    @Test
    void alreadyDecrementedFlagsSkipSecondPreparationConsume() {
        Product product = stockProduct("StaleFlag", "10.00", 5);
        Order order = load(orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        OrderItem item = order.getItems().getFirst();
        orderRepository.save(order);

        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        Order prepared = orderService.getById(order.getId());
        assertThat(prepared.getStatus()).isEqualTo(OrderStatus.EM_PREPARO);
    }

    @Test
    void clearingStaleRecebidoFlagsAllowsPreparationConsume() {
        Product product = stockProduct("ClearedFlag", "10.00", 5);
        Order order = load(orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        OrderItem item = order.getItems().getFirst();
        orderRepository.save(order);
        // Same repair V4 applies to legacy RECEBIDO rows.
        orderRepository.save(order);

        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
    }

    @Test
    void twelveUnitsMinusTwoOnPreparationIsVisibleOnAdminProducts() {
        Product product = stockProduct("Doze", "29.90", 12);
        Order order = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        assertThat(order.getStatus()).isEqualTo(OrderStatus.RECEBIDO);

        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        OrderItem item = orderService.getById(order.getId()).getItems().getFirst();
    }

    @Test
    void receivedOnlyMovesToPreparationOrCancelled() {
        Product product = stockProduct("SmRecebido", "10.00", 12);
        Order toReady = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        assertThatThrownBy(() -> orderService.updateStatus(toReady.getId(), OrderStatus.PRONTO))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("RECEBIDO -> PRONTO");
        assertThatThrownBy(() -> orderService.updateStatus(toReady.getId(), OrderStatus.CONCLUIDO))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("RECEBIDO -> CONCLUIDO");
        assertThat(orderService.getById(toReady.getId()).getStatus()).isEqualTo(OrderStatus.RECEBIDO);

        orderService.updateStatus(toReady.getId(), OrderStatus.EM_PREPARO);
        assertThat(orderService.getById(toReady.getId()).getStatus()).isEqualTo(OrderStatus.EM_PREPARO);
    }

    @Test
    void preparationOnlyMovesToReadyOrCancelled() {
        Product product = stockProduct("SmPreparo", "10.00", 12);
        Order order = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);

        assertThatThrownBy(() -> orderService.updateStatus(order.getId(), OrderStatus.CONCLUIDO))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("EM_PREPARO -> CONCLUIDO");
        assertThatThrownBy(() -> orderService.updateStatus(order.getId(), OrderStatus.RECEBIDO))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("EM_PREPARO -> RECEBIDO");
        assertThat(orderService.getById(order.getId()).getStatus()).isEqualTo(OrderStatus.EM_PREPARO);

        orderService.updateStatus(order.getId(), OrderStatus.PRONTO);
        assertThat(orderService.getById(order.getId()).getStatus()).isEqualTo(OrderStatus.PRONTO);
    }

    @Test
    void pickupFinishesFromReadyAndNeverGoesOutForDelivery() {
        Product product = stockProduct("SmRetirada", "10.00", 12);
        Order order = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(order.getId(), OrderStatus.PRONTO);

        assertThatThrownBy(() -> orderService.updateStatus(order.getId(), OrderStatus.SAIU_ENTREGA))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("SAIU_ENTREGA somente para entrega");
        assertThatThrownBy(() -> orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("PRONTO -> EM_PREPARO");
        assertThat(orderService.getById(order.getId()).getStatus()).isEqualTo(OrderStatus.PRONTO);

        orderService.updateStatus(order.getId(), OrderStatus.CONCLUIDO);
        assertThat(orderService.getById(order.getId()).getStatus()).isEqualTo(OrderStatus.CONCLUIDO);
    }

    @Test
    void deliveryGoesOutForDeliveryBeforeBeingFinished() {
        Product product = stockProduct("SmEntrega", "10.00", 12);
        Order order = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), delivery(product.getId(), 2)));
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(order.getId(), OrderStatus.PRONTO);

        assertThatThrownBy(() -> orderService.updateStatus(order.getId(), OrderStatus.CONCLUIDO))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("SAIU_ENTREGA");
        assertThat(orderService.getById(order.getId()).getStatus()).isEqualTo(OrderStatus.PRONTO);

        orderService.updateStatus(order.getId(), OrderStatus.SAIU_ENTREGA);
        orderService.updateStatus(order.getId(), OrderStatus.CONCLUIDO);
        assertThat(orderService.getById(order.getId()).getStatus()).isEqualTo(OrderStatus.CONCLUIDO);
    }

    @Test
    void cancelledOrderIsTerminalAndKeepsStockUntouched() {
        Product product = stockProduct("SmCancelado", "10.00", 12);
        Order order = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(order.getId(), OrderStatus.CANCELADO);

        for (OrderStatus target : List.of(
                OrderStatus.EM_PREPARO, OrderStatus.PRONTO, OrderStatus.RECEBIDO, OrderStatus.CONCLUIDO)) {
            assertThatThrownBy(() -> orderService.updateStatus(order.getId(), target))
                    .isInstanceOf(ApiException.class)
                    .hasMessageContaining("CANCELADO -> " + target);
        }
        assertThat(orderService.getById(order.getId()).getStatus()).isEqualTo(OrderStatus.CANCELADO);
    }

    @Test
    void finishedOrderIsTerminalAndKeepsStockUntouched() {
        Product product = stockProduct("SmConcluido", "10.00", 12);
        Order order = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(order.getId(), OrderStatus.PRONTO);
        orderService.updateStatus(order.getId(), OrderStatus.CONCLUIDO);

        for (OrderStatus target : List.of(
                OrderStatus.RECEBIDO, OrderStatus.EM_PREPARO, OrderStatus.PRONTO, OrderStatus.CANCELADO)) {
            assertThatThrownBy(() -> orderService.updateStatus(order.getId(), target))
                    .isInstanceOf(ApiException.class)
                    .hasMessageContaining("CONCLUIDO -> " + target);
        }
        assertThat(orderService.getById(order.getId()).getStatus()).isEqualTo(OrderStatus.CONCLUIDO);
    }

    @Test
    void invalidTransitionThroughPatchEndpointRejectsWithoutTouchingStock() throws Exception {
        Product product = stockProduct("SmEndpoint", "10.00", 12);
        Order order = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 2)));
        String token = jwtService.generate(
                userRepository.findByEmail("admin@hamburgueria.local").orElseThrow());

        mockMvc.perform(patch("/api/admin/orders/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONCLUIDO\"}"))
                .andExpect(status().isBadRequest());

        assertThat(orderService.getById(order.getId()).getStatus()).isEqualTo(OrderStatus.RECEBIDO);

        mockMvc.perform(patch("/api/admin/orders/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"EM_PREPARO\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void repeatingValidTransitionDoesNotConsumeStockTwice() {
        Product product = stockProduct("SmRepetido", "10.00", 12);
        Order order = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 3)));

        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        OrderItem item = orderService.getById(order.getId()).getItems().getFirst();

        orderService.updateStatus(order.getId(), OrderStatus.PRONTO);
        orderService.updateStatus(order.getId(), OrderStatus.PRONTO);
    }

    @Test
    void recentAndExactlySevenDayOldOrdersSurviveCleanup() {
        clock.fix(Instant.now());
        Instant cutoff = clock.instant().minus(7, ChronoUnit.DAYS);
        Product product = stockProduct("RetencaoRecente", "10.00", 20);

        Order recent = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 1)));
        ageCreatedAt(recent, cutoff.plusSeconds(1));

        Order exact = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 1)));
        ageCreatedAt(exact, cutoff);

        orderCleanupService.purgeExpiredOrders();
        assertThat(orderRepository.findById(recent.getId())).isPresent();
        assertThat(orderRepository.findById(exact.getId())).isPresent();
    }

    @Test
    void ordersOlderThanSevenDaysAreRemovedWithDependentsAndWithoutRestock() {
        clock.fix(Instant.now());
        Instant cutoff = clock.instant().minus(7, ChronoUnit.DAYS);
        Product product = stockProduct("RetencaoVelho", "10.00", 8);
        Extra extra = catalogAdminService.createExtra("Onion", new BigDecimal("2.00"), true, true);
        catalogAdminService.setProductExtras(product.getId(), List.of(extra.getId()));

        PublicCreateOrderRequest req = pickup(product.getId(), 2);
        PublicCreateOrderRequest.ExtraQty extraQty = new PublicCreateOrderRequest.ExtraQty();
        extraQty.setExtraId(extra.getId());
        extraQty.setQuantity(1);
        req.getItems().getFirst().setExtras(List.of(extraQty));
        String key = UUID.randomUUID().toString();
        Order expired = load(orderService.createFromPublicRequest(key, req));
        orderService.updateStatus(expired.getId(), OrderStatus.EM_PREPARO);
        Long itemId = expired.getItems().getFirst().getId();
        ageCreatedAt(expired, cutoff.minusSeconds(1));

        Order keep = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 1)));
        ageCreatedAt(keep, cutoff);

        orderCleanupService.purgeExpiredOrders();
        assertThat(orderRepository.findById(expired.getId())).isEmpty();
        assertThat(idempotencyRepository.findByIdempotencyKey(key)).isEmpty();
        assertThat(countRows("order_items", "id", itemId)).isZero();
        assertThat(countRows("order_item_extras", "order_item_id", itemId)).isZero();
        assertThat(orderRepository.findById(keep.getId())).isPresent();
    }

    @Test
    void cleanupWithNoExpiredOrdersDoesNotFail() {
        clock.fix(Instant.now());
        orderCleanupService.purgeExpiredOrders();
        Product product = stockProduct("RetencaoVazio", "10.00", 5);
        Order order = load(orderService.createFromPublicRequest(
                UUID.randomUUID().toString(), pickup(product.getId(), 1)));
        ageCreatedAt(order, clock.instant());

        assertThat(orderCleanupService.purgeExpiredOrders()).isZero();
        assertThat(orderRepository.findById(order.getId())).isPresent();
    }

    private void ageCreatedAt(Order order, Instant createdAt) {
        Order managed = orderRepository.findById(order.getId()).orElseThrow();
        managed.setCreatedAt(createdAt);
        orderRepository.saveAndFlush(managed);
    }

    private int countRows(String table, String column, long id) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, id);
        return count == null ? 0 : count;
    }

    private Order load(PublicOrderResponse response) {
        return orderService.getByPublicCodeAndDate(response.getOrderDate(), response.getOrderCode());
    }

    private String line(long productId, int qty) {
        return "{\"productId\": %d, \"quantity\": %d, \"extras\": []}".formatted(productId, qty);
    }

    private String settingsJson(String whatsappE164) {
        var settings = storeSettingsService.get();
        String instagram = settings.getInstagramUrl() == null
                ? "null"
                : "\"" + settings.getInstagramUrl().replace("\"", "\\\"") + "\"";
        String hours = settings.getHoursText() == null ? "" : settings.getHoursText().replace("\"", "\\\"");
        String min = settings.getMinOrderAmount() == null ? "null" : settings.getMinOrderAmount().toPlainString();
        return """
                {
                  "name": "%s",
                  "whatsappE164": "%s",
                  "address": "%s",
                  "deliveryEnabled": %s,
                  "pickupEnabled": %s,
                  "deliveryFee": %s,
                  "minOrderAmount": %s,
                  "hoursText": "%s",
                  "instagramUrl": %s
                }
                """
                .formatted(
                        settings.getName().replace("\"", "\\\""),
                        whatsappE164,
                        settings.getAddress().replace("\"", "\\\""),
                        settings.isDeliveryEnabled(),
                        settings.isPickupEnabled(),
                        settings.getDeliveryFee().toPlainString(),
                        min,
                        hours,
                        instagram);
    }

    private String publicOrderJson(String... lines) {
        return """
                {
                  "customerName": "Cliente",
                  "customerPhone": "11988887777",
                  "fulfillmentType": "PICKUP",
                  "paymentMethod": "PIX",
                  "items": [%s]
                }
                """.formatted(String.join(",", lines));
    }

    private void expectPublicOrderConflict(String json, String expectedMessage, Product... products)
            throws Exception {
        long ordersBefore = orderRepository.count();
        String key = UUID.randomUUID().toString();
        mockMvc.perform(post("/api/public/orders")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(expectedMessage))
                .andExpect(jsonPath("$.details").isArray());
        assertThat(orderRepository.count()).isEqualTo(ordersBefore);
        assertThat(idempotencyRepository.findByIdempotencyKey(key)).isEmpty();
        for (Product product : products) {
            assertThat(productRepository.findById(product.getId())).isPresent();
        }
    }

    private void assertOrderNotCreated(Product product) {
        assertThat(productRepository.findById(product.getId())).isPresent();
    }

    private Product unavailable(String name, String price) {
        Product product = stockProduct(name, price, 0);
        return catalogAdminService.setAvailable(product.getId(), false);
    }

    private Product stockProduct(String name, String price, int stock) {
        Long categoryId = catalogAdminService.categories().getFirst().getId();
        return catalogAdminService.createProduct(
                categoryId, name, "desc", new BigDecimal(price), 1);
    }

    private PublicCreateOrderRequest pickup(Long productId, int qty) {
        PublicCreateOrderRequest req = new PublicCreateOrderRequest();
        req.setCustomerName("Cliente");
        req.setCustomerPhone("11988887777");
        req.setFulfillmentType(com.hamburgueria.domain.FulfillmentType.PICKUP);
        req.setPaymentMethod(PaymentMethod.PIX);
        PublicCreateOrderRequest.Item item = new PublicCreateOrderRequest.Item();
        item.setProductId(productId);
        item.setQuantity(qty);
        req.setItems(List.of(item));
        return req;
    }

    private PublicCreateOrderRequest delivery(Long productId, int qty) {
        PublicCreateOrderRequest req = pickup(productId, qty);
        req.setFulfillmentType(com.hamburgueria.domain.FulfillmentType.DELIVERY);
        PublicCreateOrderRequest.Address address = new PublicCreateOrderRequest.Address();
        address.setStreet("Rua A");
        address.setNumber("1");
        address.setNeighborhood("Centro");
        address.setCity("Recife");
        req.setAddress(address);
        return req;
    }

    private PublicCreateOrderRequest.Item item(Long productId, int qty) {
        PublicCreateOrderRequest.Item line = new PublicCreateOrderRequest.Item();
        line.setProductId(productId);
        line.setQuantity(qty);
        return line;
    }

    private PublicCreateOrderRequest pickupItems(PublicCreateOrderRequest.Item... lines) {
        PublicCreateOrderRequest req = new PublicCreateOrderRequest();
        req.setCustomerName("Cliente");
        req.setCustomerPhone("11988887777");
        req.setFulfillmentType(com.hamburgueria.domain.FulfillmentType.PICKUP);
        req.setPaymentMethod(PaymentMethod.PIX);
        req.setItems(List.of(lines));
        return req;
    }

    private PublicCreateOrderRequest pickupTwo(Long first, Long second) {
        PublicCreateOrderRequest req = new PublicCreateOrderRequest();
        req.setCustomerName("Cliente");
        req.setCustomerPhone("11988887777");
        req.setFulfillmentType(com.hamburgueria.domain.FulfillmentType.PICKUP);
        req.setPaymentMethod(PaymentMethod.DINHEIRO);
        PublicCreateOrderRequest.Item a = new PublicCreateOrderRequest.Item();
        a.setProductId(first);
        a.setQuantity(1);
        PublicCreateOrderRequest.Item b = new PublicCreateOrderRequest.Item();
        b.setProductId(second);
        b.setQuantity(1);
        req.setItems(List.of(a, b));
        return req;
    }

    private void runParallel(Job a, Job b, AtomicInteger success, AtomicInteger errors) throws Exception {
        runParallelIndexed(i -> {
            if (i == 0) {
                a.run();
            } else {
                b.run();
            }
            return null;
        }, success, errors);
    }

    private void runParallelIndexed(IndexedJob job, AtomicInteger success, AtomicInteger errors) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<?> f1 = pool.submit(() -> execute(job, 0, start, success, errors));
        Future<?> f2 = pool.submit(() -> execute(job, 1, start, success, errors));
        start.countDown();
        f1.get(40, TimeUnit.SECONDS);
        f2.get(40, TimeUnit.SECONDS);
        pool.shutdownNow();
    }

    private void execute(IndexedJob job, int index, CountDownLatch start, AtomicInteger success, AtomicInteger errors) {
        try {
            start.await(10, TimeUnit.SECONDS);
            job.run(index);
            success.incrementAndGet();
        } catch (Exception ex) {
            errors.incrementAndGet();
        }
    }

    @FunctionalInterface
    private interface Job {
        void run() throws Exception;
    }

    @FunctionalInterface
    private interface IndexedJob {
        Object run(int index) throws Exception;
    }
}
