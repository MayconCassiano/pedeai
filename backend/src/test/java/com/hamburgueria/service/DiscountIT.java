package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.DiscountScope;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.DiscountValueType;
import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.PaymentMethod;
import com.hamburgueria.domain.Product;
import com.hamburgueria.repository.DiscountRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.web.dto.DiscountDtos;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import com.hamburgueria.web.dto.PublicOrderPreviewRequest;
import com.hamburgueria.web.dto.PublicOrderPreviewResponse;
import com.hamburgueria.web.dto.PublicOrderResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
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
class DiscountIT {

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
    DiscountService discountService;

    @Autowired
    DiscountRepository discountRepository;

    @Autowired
    CatalogAdminService catalogAdminService;

    @Autowired
    OrderService orderService;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    StoreSettingsService storeSettingsService;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    @AfterEach
    void clearDiscounts() {
        discountRepository.deleteAll();
    }

    @Test
    void adminCanCreateUpdateToggleAndDeleteDiscount() throws Exception {
        Long burgers = burgersId();
        String token = adminToken();
        String created = mockMvc.perform(post("/api/admin/discounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(discountJson("Promo burger", "10.00", "PERCENT", "CATEGORY", true, List.of(burgers), null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Promo burger"))
                .andExpect(jsonPath("$.scope").value("CATEGORY"))
                .andExpect(jsonPath("$.categoryIds[0]").value(burgers.intValue()))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Long id = Long.valueOf(created.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mockMvc.perform(put("/api/admin/discounts/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(discountJson("Promo editada", "5.00", "FIXED", "ORDER", true, List.of(), "20.00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Promo editada"))
                .andExpect(jsonPath("$.scope").value("ORDER"))
                .andExpect(jsonPath("$.categoryIds").isEmpty())
                .andExpect(jsonPath("$.minOrderAmount").value(20.00));

        mockMvc.perform(patch("/api/admin/discounts/" + id + "/active")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/admin/discounts").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].active").value(false));

        mockMvc.perform(delete("/api/admin/discounts/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        assertThat(discountService.list()).isEmpty();
    }

    @Test
    void categoryDiscountPersistsAndReloadsLinkedCategory() throws Exception {
        Long burgers = burgersId();
        var drinks = catalogAdminService.createCategory("Bebidas desc edit", 81, true);
        String token = adminToken();
        String created = mockMvc.perform(post("/api/admin/discounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(discountJson("Só burger", "15.00", "PERCENT", "CATEGORY", true, List.of(burgers), null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("CATEGORY"))
                .andExpect(jsonPath("$.categoryIds[0]").value(burgers.intValue()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Long id = Long.valueOf(created.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mockMvc.perform(get("/api/admin/discounts").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.intValue()))
                .andExpect(jsonPath("$[0].scope").value("CATEGORY"))
                .andExpect(jsonPath("$[0].categoryIds[0]").value(burgers.intValue()));

        mockMvc.perform(put("/api/admin/discounts/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(discountJson("Só burger", "15.00", "PERCENT", "CATEGORY", true, List.of(drinks.getId()), null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryIds[0]").value(drinks.getId().intValue()))
                .andExpect(jsonPath("$.categoryIds.length()").value(1));
    }

    @Test
    void adminEndpointsRejectAnonymousAccess() throws Exception {
        mockMvc.perform(get("/api/admin/discounts")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/discounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicCatalogExposesOnlyCurrentDiscounts() throws Exception {
        discountService.create(body(
                "10% burgers",
                "10.00",
                DiscountValueType.PERCENT,
                DiscountScope.CATEGORY,
                true,
                List.of(burgersId()),
                null));
        discountService.create(new DiscountDtos.DiscountBody(
                "Futuro",
                new BigDecimal("20.00"),
                DiscountValueType.FIXED,
                DiscountScope.ORDER,
                true,
                LocalDate.now().plusDays(2),
                LocalDate.now().plusDays(10),
                null,
                List.of()));

        mockMvc.perform(get("/api/public/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discounts.length()").value(1))
                .andExpect(jsonPath("$.discounts[0].name").value("10% burgers"))
                .andExpect(jsonPath("$.discounts[0].scope").value("CATEGORY"))
                .andExpect(jsonPath("$.discounts[0].categoryIds[0]").value(burgersId().intValue()));
    }

    @Test
    void rejectsInvalidDiscountRules() {
        Long burgers = burgersId();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> discountService.create(body(
                        "Alto",
                        "120.00",
                        DiscountValueType.PERCENT,
                        DiscountScope.ORDER,
                        true,
                        List.of(),
                        null)))
                .hasMessageContaining("100");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> discountService.create(body(
                        "Sem cat",
                        "10.00",
                        DiscountValueType.PERCENT,
                        DiscountScope.CATEGORY,
                        true,
                        List.of(),
                        null)))
                .hasMessageContaining("categoria");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> discountService.create(body(
                        "Negativo",
                        "10.00",
                        DiscountValueType.FIXED,
                        DiscountScope.ORDER,
                        true,
                        List.of(),
                        "-1.00")))
                .hasMessageContaining("mínimo");
        discountService.create(body(
                "Válido",
                "10.00",
                DiscountValueType.PERCENT,
                DiscountScope.CATEGORY,
                true,
                List.of(burgers),
                null));
        assertThat(discountService.list()).hasSize(1);
    }

    @Test
    void previewAndCreateUseBackendPricesAndIgnoreClientTotals() {
        Product burger = product("Classic", "25.00");
        Extra extra = catalogAdminService.createExtra("Bacon", new BigDecimal("5.00"), true, true, burgersId());
        catalogAdminService.setProductExtras(burger.getId(), List.of(extra.getId()));
        discountService.create(body(
                "10% pedido",
                "10.00",
                DiscountValueType.PERCENT,
                DiscountScope.ORDER,
                true,
                List.of(),
                null));

        PublicCreateOrderRequest req = pickup(burger.getId(), 1);
        PublicCreateOrderRequest.ExtraQty extraQty = new PublicCreateOrderRequest.ExtraQty();
        extraQty.setExtraId(extra.getId());
        extraQty.setQuantity(1);
        req.getItems().getFirst().setExtras(List.of(extraQty));

        PublicOrderPreviewRequest previewReq = new PublicOrderPreviewRequest();
        previewReq.setItems(req.getItems());
        previewReq.setFulfillmentType(FulfillmentType.PICKUP);
        PublicOrderPreviewResponse preview = orderService.preview(previewReq);
        assertThat(preview.getSubtotal()).isEqualByComparingTo("30.00");
        assertThat(preview.getDiscountAmount()).isEqualByComparingTo("3.00");
        assertThat(preview.getDiscountName()).isEqualTo("10% pedido");
        assertThat(preview.getDeliveryFee()).isEqualByComparingTo("0.00");
        assertThat(preview.getTotal()).isEqualByComparingTo("27.00");

        PublicOrderResponse created = orderService.createFromPublicRequest(UUID.randomUUID().toString(), req);
        assertThat(created.getSubtotal()).isEqualByComparingTo("30.00");
        assertThat(created.getDiscountAmount()).isEqualByComparingTo("3.00");
        assertThat(created.getDiscountName()).isEqualTo("10% pedido");
        assertThat(created.getTotal()).isEqualByComparingTo("27.00");
        assertThat(created.getMessage()).contains("Desconto: R$ 3,00");
        assertThat(created.getMessage()).contains("TOTAL: R$ 27,00");

        Order stored = orderRepository.findByPublicCodeAndOrderDate(created.getOrderCode(), created.getOrderDate())
                .orElseThrow();
        assertThat(stored.getDiscountAmount()).isEqualByComparingTo("3.00");
        assertThat(stored.getDiscountName()).isEqualTo("10% pedido");
        assertThat(stored.getTotal()).isEqualByComparingTo("27.00");
    }

    @Test
    void minPurchaseAppliesAt50DropsBelowAndReturnsAbove() {
        Product burger = product("Min 50 burger", "25.00");
        discountService.create(body(
                "teste 10%",
                "10.00",
                DiscountValueType.PERCENT,
                DiscountScope.CATEGORY,
                true,
                List.of(burgersId()),
                "50.00"));

        PublicOrderPreviewRequest below = new PublicOrderPreviewRequest();
        below.setItems(pickup(burger.getId(), 1).getItems());
        below.setFulfillmentType(FulfillmentType.PICKUP);
        PublicOrderPreviewResponse belowPreview = orderService.preview(below);
        assertThat(belowPreview.getSubtotal()).isEqualByComparingTo("25.00");
        assertThat(belowPreview.getDiscountAmount()).isEqualByComparingTo("0.00");
        assertThat(belowPreview.getTotal()).isEqualByComparingTo("25.00");

        PublicOrderPreviewRequest exact = new PublicOrderPreviewRequest();
        exact.setItems(pickup(burger.getId(), 2).getItems());
        exact.setFulfillmentType(FulfillmentType.PICKUP);
        PublicOrderPreviewResponse exactPreview = orderService.preview(exact);
        assertThat(exactPreview.getSubtotal()).isEqualByComparingTo("50.00");
        assertThat(exactPreview.getDiscountAmount()).isEqualByComparingTo("5.00");
        assertThat(exactPreview.getDiscountName()).isEqualTo("teste 10%");
        assertThat(exactPreview.getTotal()).isEqualByComparingTo("45.00");

        PublicOrderPreviewRequest above = new PublicOrderPreviewRequest();
        above.setItems(pickup(burger.getId(), 3).getItems());
        above.setFulfillmentType(FulfillmentType.PICKUP);
        PublicOrderPreviewResponse abovePreview = orderService.preview(above);
        assertThat(abovePreview.getSubtotal()).isEqualByComparingTo("75.00");
        assertThat(abovePreview.getDiscountAmount()).isEqualByComparingTo("7.50");
        assertThat(abovePreview.getTotal()).isEqualByComparingTo("67.50");

        PublicOrderResponse createdBelow =
                orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(burger.getId(), 1));
        assertThat(createdBelow.getDiscountAmount()).isEqualByComparingTo("0.00");
        assertThat(createdBelow.getTotal()).isEqualByComparingTo("25.00");

        PublicOrderResponse createdExact =
                orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(burger.getId(), 2));
        assertThat(createdExact.getDiscountAmount()).isEqualByComparingTo("5.00");
        assertThat(createdExact.getTotal()).isEqualByComparingTo("45.00");
    }

    @Test
    void minPurchaseIgnoresItemsOutsideEligibleScope() {
        Category drinks = catalogAdminService.createCategory("Bebidas min", 82, true);
        Product burger = product("Burger min mix", "25.00");
        Product soda = catalogAdminService.createProduct(
                drinks.getId(), "Refri min", "desc", new BigDecimal("30.00"), 1);
        discountService.create(body(
                "Cat 10% min 50",
                "10.00",
                DiscountValueType.PERCENT,
                DiscountScope.CATEGORY,
                true,
                List.of(burgersId()),
                "50.00"));

        PublicCreateOrderRequest req = pickup(burger.getId(), 1);
        PublicCreateOrderRequest.Item sodaItem = new PublicCreateOrderRequest.Item();
        sodaItem.setProductId(soda.getId());
        sodaItem.setQuantity(1);
        List<PublicCreateOrderRequest.Item> items = new ArrayList<>(req.getItems());
        items.add(sodaItem);
        req.setItems(items);

        PublicOrderPreviewRequest previewReq = new PublicOrderPreviewRequest();
        previewReq.setItems(req.getItems());
        previewReq.setFulfillmentType(FulfillmentType.PICKUP);
        PublicOrderPreviewResponse preview = orderService.preview(previewReq);
        assertThat(preview.getSubtotal()).isEqualByComparingTo("55.00");
        assertThat(preview.getDiscountAmount()).isEqualByComparingTo("0.00");
        assertThat(preview.getTotal()).isEqualByComparingTo("55.00");
    }

    @Test
    void categoryDiscountDoesNotApplyToExtrasOrOtherCategories() {
        Category drinks = catalogAdminService.createCategory("Bebidas desc", 80, true);
        Product burger = product("Burger desc", "20.00");
        Product soda = catalogAdminService.createProduct(
                drinks.getId(), "Refri desc", "desc", new BigDecimal("8.00"), 1);
        Extra extra = catalogAdminService.createExtra("Cheddar desc", new BigDecimal("4.00"), true, true, burgersId());
        catalogAdminService.setProductExtras(burger.getId(), List.of(extra.getId()));
        discountService.create(body(
                "20% burger",
                "20.00",
                DiscountValueType.PERCENT,
                DiscountScope.CATEGORY,
                true,
                List.of(burgersId()),
                null));

        PublicCreateOrderRequest req = pickup(burger.getId(), 1);
        PublicCreateOrderRequest.Item sodaItem = new PublicCreateOrderRequest.Item();
        sodaItem.setProductId(soda.getId());
        sodaItem.setQuantity(1);
        PublicCreateOrderRequest.ExtraQty extraQty = new PublicCreateOrderRequest.ExtraQty();
        extraQty.setExtraId(extra.getId());
        extraQty.setQuantity(1);
        req.getItems().getFirst().setExtras(List.of(extraQty));
        List<PublicCreateOrderRequest.Item> items = new ArrayList<>(req.getItems());
        items.add(sodaItem);
        req.setItems(items);

        PublicOrderResponse created = orderService.createFromPublicRequest(UUID.randomUUID().toString(), req);
        assertThat(created.getSubtotal()).isEqualByComparingTo("32.00");
        assertThat(created.getDiscountAmount()).isEqualByComparingTo("4.00");
        assertThat(created.getTotal()).isEqualByComparingTo("28.00");
    }

    @Test
    void appliesSingleBestDiscountAndKeepsSnapshotAfterDeletion() {
        Product burger = product("Snap burger", "40.00");
        discountService.create(body(
                "Fraco",
                "2.00",
                DiscountValueType.FIXED,
                DiscountScope.ORDER,
                true,
                List.of(),
                null));
        var winner = discountService.create(body(
                "Melhor",
                "8.00",
                DiscountValueType.FIXED,
                DiscountScope.ORDER,
                true,
                List.of(),
                null));

        PublicOrderResponse created =
                orderService.createFromPublicRequest(UUID.randomUUID().toString(), pickup(burger.getId(), 1));
        assertThat(created.getDiscountName()).isEqualTo("Melhor");
        assertThat(created.getDiscountAmount()).isEqualByComparingTo("8.00");
        assertThat(created.getTotal()).isEqualByComparingTo("32.00");

        discountService.delete(winner.id());
        Order stored = orderRepository.findByPublicCodeAndOrderDate(created.getOrderCode(), created.getOrderDate())
                .orElseThrow();
        assertThat(stored.getDiscountName()).isEqualTo("Melhor");
        assertThat(stored.getDiscountAmount()).isEqualByComparingTo("8.00");
        assertThat(stored.getTotal()).isEqualByComparingTo("32.00");
    }

    @Test
    void deliveryPreviewKeepsFreightAndAppliesDiscountToSubtotalOnly() {
        var settings = storeSettingsService.get();
        storeSettingsService.update(
                settings.getName(),
                settings.getWhatsappE164(),
                settings.getAddress(),
                true,
                true,
                new BigDecimal("8.00"),
                settings.getMinOrderAmount(),
                settings.getHoursText(),
                settings.getInstagramUrl());
        Product burger = product("Entrega desc", "20.00");
        discountService.create(body(
                "5 reais",
                "5.00",
                DiscountValueType.FIXED,
                DiscountScope.ORDER,
                true,
                List.of(),
                null));

        PublicCreateOrderRequest req = pickup(burger.getId(), 1);
        req.setFulfillmentType(FulfillmentType.DELIVERY);
        PublicCreateOrderRequest.Address address = new PublicCreateOrderRequest.Address();
        address.setStreet("Rua A");
        address.setNumber("1");
        address.setNeighborhood("Centro");
        address.setCity("Recife");
        req.setAddress(address);

        PublicOrderPreviewRequest previewReq = new PublicOrderPreviewRequest();
        previewReq.setItems(req.getItems());
        previewReq.setFulfillmentType(FulfillmentType.DELIVERY);
        PublicOrderPreviewResponse preview = orderService.preview(previewReq);
        assertThat(preview.getSubtotal()).isEqualByComparingTo("20.00");
        assertThat(preview.getDiscountAmount()).isEqualByComparingTo("5.00");
        assertThat(preview.getDeliveryFee()).isEqualByComparingTo("8.00");
        assertThat(preview.getTotal()).isEqualByComparingTo("23.00");

        PublicOrderResponse created = orderService.createFromPublicRequest(UUID.randomUUID().toString(), req);
        assertThat(created.getTotal()).isEqualByComparingTo("23.00");
        assertThat(created.getMessage()).contains("Desconto: R$ 5,00");
        assertThat(created.getMessage()).contains("Frete: R$ 8,00");
        assertThat(created.getMessage()).contains("TOTAL: R$ 23,00");
    }

    private Long burgersId() {
        return catalogAdminService.categories().getFirst().getId();
    }

    private Product product(String name, String price) {
        return catalogAdminService.createProduct(burgersId(), name, "desc", new BigDecimal(price), 1);
    }

    private String adminToken() {
        return jwtService.generate(userRepository.findByEmail("admin@hamburgueria.local").orElseThrow());
    }

    private PublicCreateOrderRequest pickup(Long productId, int qty) {
        PublicCreateOrderRequest req = new PublicCreateOrderRequest();
        req.setCustomerName("Cliente");
        req.setCustomerPhone("11988887777");
        req.setFulfillmentType(FulfillmentType.PICKUP);
        req.setPaymentMethod(PaymentMethod.PIX);
        PublicCreateOrderRequest.Item item = new PublicCreateOrderRequest.Item();
        item.setProductId(productId);
        item.setQuantity(qty);
        req.setItems(List.of(item));
        return req;
    }

    private DiscountDtos.DiscountBody body(
            String name,
            String value,
            DiscountValueType type,
            DiscountScope scope,
            boolean active,
            List<Long> categoryIds,
            String min) {
        return new DiscountDtos.DiscountBody(
                name,
                new BigDecimal(value),
                type,
                scope,
                active,
                LocalDate.now().minusDays(1),
                LocalDate.now().plusDays(10),
                min == null ? null : new BigDecimal(min),
                categoryIds);
    }

    private String discountJson(
            String name,
            String value,
            String type,
            String scope,
            boolean active,
            List<Long> categoryIds,
            String min) {
        String cats = categoryIds.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("");
        String minJson = min == null ? "null" : min;
        return """
                {
                  "name": "%s",
                  "value": %s,
                  "valueType": "%s",
                  "scope": "%s",
                  "active": %s,
                  "startsOn": "%s",
                  "endsOn": "%s",
                  "minOrderAmount": %s,
                  "categoryIds": [%s]
                }
                """.formatted(
                name,
                value,
                type,
                scope,
                active,
                LocalDate.now().minusDays(1),
                LocalDate.now().plusDays(10),
                minJson,
                cats);
    }
}
