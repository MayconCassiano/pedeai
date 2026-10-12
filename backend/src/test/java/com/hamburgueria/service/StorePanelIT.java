package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hamburgueria.config.AdjustableClock;
import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderStatus;
import com.hamburgueria.domain.PaymentMethod;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreMembership;
import com.hamburgueria.domain.StoreSettings;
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
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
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
class StorePanelIT {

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
    CategoryRepository categoryRepository;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    ExtraRepository extraRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    StoreMembershipRepository storeMembershipRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JwtService jwtService;

    @Autowired
    OrderService orderService;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    OrderCleanupService orderCleanupService;

    @Autowired
    ImageStorageService imageStorageService;

    @Autowired
    AdjustableClock clock;

    @AfterEach
    void cleanup() {
        RequestStoreHolder.clear();
        clock.resetToSystem();
    }

    @Test
    void membershipListAndCatalogStayInsideAuthorizedStores() throws Exception {
        OpenStore joao = openStore("Painel João", "painel-joao");
        OpenStore maria = openStore("Painel Maria", "painel-maria");
        String joaoToken = tokenFor(member("painel-joao@loja.test", joao.store()));
        User bothUser = member("painel-ambos@loja.test", joao.store());
        link(bothUser, maria.store());
        String bothToken = tokenFor(bothUser);
        String adminToken = jwtService.generate(
                userRepository.findByEmailIgnoreCase("admin@hamburgueria.local").orElseThrow());

        mockMvc.perform(get("/api/admin/stores").header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("painel-joao")))
                .andExpect(content().string(not(containsString("painel-maria"))));
        mockMvc.perform(get("/api/admin/stores").header("Authorization", "Bearer " + bothToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("painel-joao")))
                .andExpect(content().string(containsString("painel-maria")));
        mockMvc.perform(get("/api/admin/stores").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/products").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Classic Burger")));

        mockMvc.perform(post("/api/admin/stores/painel-joao/categories")
                        .header("Authorization", "Bearer " + joaoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Lanches João\",\"sortOrder\":2,\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Lanches João"));
        String created = mockMvc.perform(post("/api/admin/stores/painel-joao/products")
                        .header("Authorization", "Bearer " + joaoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":%d,"name":"Burger do João","description":"isolado","price":12.50,"sortOrder":1,"extraIds":[]}
                                """.formatted(joao.category().getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Burger do João"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(created).doesNotContain("Produto painel-maria");

        mockMvc.perform(get("/api/admin/stores/painel-joao/products").header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Burger do João")))
                .andExpect(content().string(not(containsString("Produto painel-maria"))));
        mockMvc.perform(get("/api/admin/stores/painel-maria/categories").header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/admin/stores/painel-joao/products")
                        .header("Authorization", "Bearer " + joaoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":%d,"name":"Invasão","description":"x","price":1.00,"sortOrder":1,"extraIds":[]}
                                """.formatted(maria.category().getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Categoria inválida"));
        assertThat(productRepository.findAll())
                .noneMatch(product -> "Invasão".equals(product.getName()));
    }

    @Test
    void dashboardHistoryExportAndDeleteStayInsideTheStore() throws Exception {
        OpenStore joao = openStore("Vendas João", "vendas-joao");
        OpenStore maria = openStore("Vendas Maria", "vendas-maria");
        String joaoToken = tokenFor(member("vendas-joao@loja.test", joao.store()));
        Order joaoOrder = conclude(joao.store(), place(joao.store(), joao.product().getId(), "Cliente João"));
        Order mariaOrder = conclude(maria.store(), place(maria.store(), maria.product().getId(), "Cliente Maria"));
        String day = joaoOrder.getOrderDate().toString();

        mockMvc.perform(get("/api/admin/stores/vendas-joao/dashboard")
                        .param("from", day)
                        .param("to", day)
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders").value(1))
                .andExpect(content().string(containsString("Produto vendas-joao")))
                .andExpect(content().string(not(containsString("Produto vendas-maria"))));
        mockMvc.perform(get("/api/admin/stores/vendas-maria/dashboard")
                        .param("from", day)
                        .param("to", day)
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/stores/vendas-joao/orders/" + mariaOrder.getId())
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/admin/stores/vendas-joao/history/preview")
                        .param("from", day)
                        .param("to", day)
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));

        byte[] xlsx = mockMvc.perform(get("/api/admin/stores/vendas-joao/history/export")
                        .param("from", day)
                        .param("to", day)
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        String sheet = workbookText(xlsx);
        assertThat(sheet).contains("Produto vendas-joao");
        assertThat(sheet).doesNotContain("Produto vendas-maria");

        mockMvc.perform(delete("/api/admin/stores/vendas-joao/history")
                        .param("from", day)
                        .param("to", day)
                        .param("confirm", "false")
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isBadRequest());
        assertThat(orderRepository.findById(joaoOrder.getId())).isPresent();

        mockMvc.perform(delete("/api/admin/stores/vendas-joao/history")
                        .param("from", day)
                        .param("to", day)
                        .param("confirm", "true")
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(1));
        assertThat(orderRepository.findById(joaoOrder.getId())).isEmpty();
        assertThat(orderRepository.findById(mariaOrder.getId())).isPresent();
    }

    @Test
    void imageUploadAndDeleteStayInsideTheStoreWhileLegacyFilesRemain() throws Exception {
        OpenStore joao = openStore("Foto João", "foto-joao");
        OpenStore maria = openStore("Foto Maria", "foto-maria");
        String joaoToken = tokenFor(member("foto-joao@loja.test", joao.store()));
        String mariaToken = tokenFor(member("foto-maria@loja.test", maria.store()));
        byte[] bytes = {9, 8, 7, 6};

        String body = mockMvc.perform(multipart("/api/admin/stores/foto-joao/products/" + joao.product().getId() + "/image")
                        .file(new MockMultipartFile("file", "cliente.jpg", "image/jpeg", bytes))
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imagePath").value(org.hamcrest.Matchers.startsWith(
                        "stores/" + joao.store().getId() + "/products/")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String imagePath = body.replaceAll(".*\"imagePath\":\"([^\"]+)\".*", "$1");
        assertThat(imagePath).doesNotContain("cliente");
        String filename = imagePath.substring(imagePath.lastIndexOf('/') + 1);

        mockMvc.perform(get("/api/public/images/stores/" + joao.store().getId() + "/products/" + filename))
                .andExpect(status().isOk())
                .andExpect(content().bytes(bytes));
        mockMvc.perform(multipart("/api/admin/stores/foto-joao/products/" + maria.product().getId() + "/image")
                        .file(new MockMultipartFile("file", "invasao.jpg", "image/jpeg", new byte[] {1}))
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(multipart("/api/admin/stores/foto-maria/products/" + maria.product().getId() + "/image")
                        .file(new MockMultipartFile("file", "invasao.jpg", "image/jpeg", new byte[] {1}))
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isNotFound());

        assertThat(imageStorageService.deleteIfOwned(maria.store().getId(), imagePath)).isFalse();
        mockMvc.perform(get("/api/public/images/stores/" + joao.store().getId() + "/products/" + filename))
                .andExpect(status().isOk());

        String legacy = imageStorageService.store(
                new MockMultipartFile("file", "antiga.jpg", "image/jpeg", new byte[] {3, 3, 3}));
        mockMvc.perform(get("/api/public/images/" + legacy))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new byte[] {3, 3, 3}));

        mockMvc.perform(delete("/api/admin/stores/foto-joao/products/" + joao.product().getId())
                        .header("Authorization", "Bearer " + joaoToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/public/images/stores/" + joao.store().getId() + "/products/" + filename))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/images/" + legacy))
                .andExpect(status().isOk());
        assertThat(productRepository.findById(maria.product().getId())).isPresent();
        assertThat(mariaToken).isNotBlank();
    }

    @Test
    void scheduledCleanupRemovesOnlyExpiredOrdersOfEachStore() {
        OpenStore joao = openStore("Limpeza João", "limpeza-joao");
        OpenStore maria = openStore("Limpeza Maria", "limpeza-maria");
        Order expiredJoao = place(joao.store(), joao.product().getId(), "Velho João");
        Order keptJoao = place(joao.store(), joao.product().getId(), "Recente João");
        Order expiredMaria = place(maria.store(), maria.product().getId(), "Velha Maria");
        Order keptMaria = place(maria.store(), maria.product().getId(), "Recente Maria");

        clock.fix(Instant.parse("2026-10-11T15:00:00Z"));
        Instant cutoff = clock.instant().minus(7, ChronoUnit.DAYS);
        age(expiredJoao, cutoff.minusSeconds(1));
        age(expiredMaria, cutoff.minusSeconds(2));
        age(keptJoao, cutoff);
        age(keptMaria, cutoff.plusSeconds(1));

        int removed = orderCleanupService.purgeExpiredOrders();

        assertThat(removed).isEqualTo(2);
        assertThat(orderRepository.findById(expiredJoao.getId())).isEmpty();
        assertThat(orderRepository.findById(expiredMaria.getId())).isEmpty();
        assertThat(orderRepository.findById(keptJoao.getId())).isPresent();
        assertThat(orderRepository.findById(keptMaria.getId())).isPresent();
    }

    private void age(Order order, Instant createdAt) {
        Order managed = orderRepository.findById(order.getId()).orElseThrow();
        managed.setCreatedAt(createdAt);
        orderRepository.saveAndFlush(managed);
    }

    private Order conclude(Store store, Order order) {
        orderService.updateStatus(store, order.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(store, order.getId(), OrderStatus.PRONTO);
        return orderService.updateStatus(store, order.getId(), OrderStatus.CONCLUIDO);
    }

    private Order place(Store store, Long productId, String customer) {
        PublicCreateOrderRequest request = new PublicCreateOrderRequest();
        request.setCustomerName(customer);
        request.setCustomerPhone("11988887777");
        request.setFulfillmentType(FulfillmentType.PICKUP);
        request.setPaymentMethod(PaymentMethod.PIX);
        PublicCreateOrderRequest.Item item = new PublicCreateOrderRequest.Item();
        item.setProductId(productId);
        item.setQuantity(1);
        request.setItems(List.of(item));
        var response = orderService.createForStore(store, UUID.randomUUID().toString(), request);
        return orderService.getByPublicCodeAndDate(store, response.getOrderDate(), response.getOrderCode());
    }

    private static String workbookText(byte[] xlsx) throws Exception {
        DataFormatter formatter = new DataFormatter();
        StringBuilder text = new StringBuilder();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            for (int sheet = 0; sheet < workbook.getNumberOfSheets(); sheet++) {
                for (Row row : workbook.getSheetAt(sheet)) {
                    for (Cell cell : row) {
                        text.append(formatter.formatCellValue(cell)).append('\n');
                    }
                }
            }
        }
        return text.toString();
    }

    private void link(User user, Store store) {
        StoreMembership membership = new StoreMembership();
        membership.setUser(user);
        membership.setStore(store);
        storeMembershipRepository.saveAndFlush(membership);
    }

    private String tokenFor(User user) {
        return jwtService.generate(user);
    }

    private User member(String email, Store store) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("unused-test-secret"));
        user.setRole(Role.STORE_ADMIN);
        user.setEnabled(true);
        user.setTokenVersion(0);
        user = userRepository.saveAndFlush(user);
        link(user, store);
        return user;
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

    private record OpenStore(Store store, Category category, Product product, Extra extra) {}
}
