package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hamburgueria.config.AdjustableClock;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderStatus;
import com.hamburgueria.domain.PaymentMethod;
import com.hamburgueria.domain.Product;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import com.hamburgueria.web.dto.PublicOrderResponse;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
class SalesDashboardIT {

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
    SalesDashboardService salesDashboardService;

    @Autowired
    SalesHistoryService salesHistoryService;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    AdjustableClock clock;

    @Autowired
    ZoneId zoneId;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    @AfterEach
    void resetClock() {
        clock.resetToSystem();
    }

    @Test
    void dashboardCountsOnlyCompletedOrdersAndPaidRevenue() throws Exception {
        LocalDate day = LocalDate.of(2026, 3, 10);
        LocalDate otherDay = LocalDate.of(2026, 3, 11);
        Product classic = product("Dash Classic", "30.00");
        Product side = product("Dash Side", "10.00");
        Extra bacon = catalogAdminService.createExtra("Dash Bacon", new BigDecimal("5.00"), true, true);
        catalogAdminService.setProductExtras(classic.getId(), List.of(bacon.getId()));

        Order completedPaid = conclude(createOn(day, withExtra(classic.getId(), 2, bacon.getId())));
        orderService.updatePaymentPaid(completedPaid.getId(), true);
        Order completedUnpaid = conclude(createOn(day, pickup(side.getId(), 1)));
        Order cancelled = load(createOn(day, pickup(classic.getId(), 1)));
        orderService.updateStatus(cancelled.getId(), OrderStatus.CANCELADO);
        Order preparing = load(createOn(day, pickup(side.getId(), 3)));
        orderService.updateStatus(preparing.getId(), OrderStatus.EM_PREPARO);
        Order outside = conclude(createOn(otherDay, pickup(classic.getId(), 1)));
        orderService.updatePaymentPaid(outside.getId(), true);

        DateRange period = DateRange.parse("2026-03-10", "2026-03-10");
        var dashboard = salesDashboardService.dashboard(period);

        assertThat(dashboard.totalOrders()).isEqualTo(2);
        assertThat(dashboard.receivedAmount()).isEqualByComparingTo("65.00");
        assertThat(dashboard.averageTicket()).isEqualByComparingTo("37.50");
        assertThat(dashboard.dailySales()).hasSize(1);
        assertThat(dashboard.dailySales().getFirst().amount()).isEqualByComparingTo("75.00");
        assertThat(dashboard.topProducts())
                .extracting(row -> row.productName() + ":" + row.quantity())
                .containsExactly("Dash Classic:2", "Dash Side:1");

        String token = adminToken();
        mockMvc.perform(get("/api/admin/dashboard").param("from", "2026-03-10").param("to", "2026-03-10"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + token)
                        .param("from", "2026-03-10")
                        .param("to", "2026-03-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders").value(2))
                .andExpect(jsonPath("$.receivedAmount").value(65.00))
                .andExpect(jsonPath("$.averageTicket").value(37.50))
                .andExpect(jsonPath("$.dailySales[0].amount").value(75.00))
                .andExpect(jsonPath("$.topProducts[0].productName").value("Dash Classic"))
                .andExpect(jsonPath("$.topProducts[0].quantity").value(2));

        mockMvc.perform(get("/api/admin/orders")
                        .header("Authorization", "Bearer " + token)
                        .param("from", "2026-03-10")
                        .param("to", "2026-03-10")
                        .param("status", "CONCLUIDO")
                        .param("fulfillmentType", "PICKUP")
                        .param("paymentPaid", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(completedPaid.getId().intValue()));
    }

    @Test
    void rankingKeepsHistoricalNameAfterProductChangeAndDelete() {
        LocalDate day = LocalDate.of(2026, 4, 2);
        Product product = product("Nome histórico", "22.00");
        Order order = conclude(createOn(day, pickup(product.getId(), 4)));
        orderService.updatePaymentPaid(order.getId(), true);
        catalogAdminService.updateProduct(
                product.getId(),
                product.getCategory().getId(),
                "Nome atual",
                "desc",
                new BigDecimal("99.00"),
                1);
        catalogAdminService.deleteProduct(product.getId());

        var dashboard = salesDashboardService.dashboard(DateRange.parse("2026-04-02", "2026-04-02"));
        assertThat(dashboard.topProducts()).hasSize(1);
        assertThat(dashboard.topProducts().getFirst().productName()).isEqualTo("Nome histórico");
        assertThat(dashboard.topProducts().getFirst().quantity()).isEqualTo(4);
        assertThat(orderRepository.findById(order.getId())).isPresent();
    }

    @Test
    void historyExportAndDeleteOnlyTerminalOrdersAfterSuccessfulXlsx() throws Exception {
        LocalDate day = LocalDate.of(2026, 5, 8);
        Product product = product("Hist Burger", "15.00");
        Extra extra = catalogAdminService.createExtra("Hist Extra", new BigDecimal("2.00"), true, true);
        catalogAdminService.setProductExtras(product.getId(), List.of(extra.getId()));

        Order completed = conclude(createOn(day, withExtra(product.getId(), 1, extra.getId())));
        orderService.updatePaymentPaid(completed.getId(), true);
        Order cancelled = load(createOn(day, pickup(product.getId(), 1)));
        orderService.updateStatus(cancelled.getId(), OrderStatus.CANCELADO);
        Order open = load(createOn(day, pickup(product.getId(), 1)));

        DateRange period = DateRange.parse("2026-05-08", "2026-05-08");
        assertThat(salesHistoryService.preview(period).count()).isEqualTo(2);
        assertThatThrownBy(() -> salesHistoryService.clear(period, false))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Confirme");
        assertThat(orderRepository.findById(completed.getId())).isPresent();

        String token = adminToken();
        MvcResult exported = mockMvc.perform(get("/api/admin/history/export")
                        .header("Authorization", "Bearer " + token)
                        .param("from", "2026-05-08")
                        .param("to", "2026-05-08"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Content-Type",
                        org.hamcrest.Matchers.containsString(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")))
                .andExpect(header().string(
                        "Content-Disposition",
                        org.hamcrest.Matchers.containsString("historico-pedidos-2026-05-08-2026-05-08.xlsx")))
                .andReturn();
        byte[] xlsx = exported.getResponse().getContentAsByteArray();
        assertThat(PoiOrderReportWriter.isXlsx(xlsx)).isTrue();
        assertThat(xlsx.length).isGreaterThan(200);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet pedidos = workbook.getSheet("Pedidos");
            Sheet resumo = workbook.getSheet("Resumo");
            assertThat(pedidos.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Data");
            assertThat(codes(pedidos)).containsExactlyInAnyOrder(completed.getPublicCode(), cancelled.getPublicCode());
            assertThat(codes(pedidos)).doesNotContain(open.getPublicCode());
            assertThat(resumo.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(1);
            assertThat(resumo.getRow(6).getCell(0).getStringCellValue()).isEqualTo("Hist Burger");
            assertThat(produtoCell(pedidos, completed.getPublicCode())).contains("Hist Burger");
            assertThat(extraCell(pedidos, completed.getPublicCode())).contains("Hist Extra");
        }

        mockMvc.perform(delete("/api/admin/history")
                        .header("Authorization", "Bearer " + token)
                        .param("from", "2026-05-08")
                        .param("to", "2026-05-08"))
                .andExpect(status().isBadRequest());
        assertThat(orderRepository.findById(completed.getId())).isPresent();

        mockMvc.perform(delete("/api/admin/history")
                        .header("Authorization", "Bearer " + token)
                        .param("from", "2026-05-08")
                        .param("to", "2026-05-08")
                        .param("confirm", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(2));

        assertThat(orderRepository.findById(completed.getId())).isEmpty();
        assertThat(orderRepository.findById(cancelled.getId())).isEmpty();
        assertThat(orderRepository.findById(open.getId())).isPresent();
        assertThat(orderService.getById(open.getId()).getStatus()).isEqualTo(OrderStatus.RECEBIDO);
    }

    @Test
    void historyExportWithoutOrdersStillReturnsValidXlsx() throws Exception {
        MvcResult exported = mockMvc.perform(get("/api/admin/history/export")
                        .header("Authorization", "Bearer " + adminToken())
                        .param("from", "2010-01-01")
                        .param("to", "2010-01-02"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Content-Type",
                        org.hamcrest.Matchers.containsString(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".xlsx")))
                .andReturn();
        byte[] xlsx = exported.getResponse().getContentAsByteArray();
        assertThat(PoiOrderReportWriter.isXlsx(xlsx)).isTrue();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertThat(workbook.getSheet("Pedidos").getRow(0).getCell(0).getStringCellValue()).isEqualTo("Data");
            assertThat(workbook.getSheet("Pedidos").getRow(1).getCell(0).getStringCellValue())
                    .isEqualTo(PoiOrderReportWriter.EMPTY_FILTERS_MESSAGE);
        }
    }

    @Test
    void emptyPeriodHasZeroTicketAndEmptyChart() {
        var dashboard = salesDashboardService.dashboard(DateRange.parse("2010-01-01", "2010-01-02"));
        assertThat(dashboard.totalOrders()).isZero();
        assertThat(dashboard.receivedAmount()).isEqualByComparingTo("0.00");
        assertThat(dashboard.averageTicket()).isEqualByComparingTo("0.00");
        assertThat(dashboard.dailySales()).isEmpty();
        assertThat(dashboard.topProducts()).isEmpty();
    }

    private List<String> codes(Sheet sheet) {
        java.util.ArrayList<String> values = new java.util.ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row != null && row.getCell(1) != null) {
                values.add(row.getCell(1).getStringCellValue());
            }
        }
        return values;
    }

    private String produtoCell(Sheet sheet, String code) {
        return cellByCode(sheet, code, 6);
    }

    private String extraCell(Sheet sheet, String code) {
        return cellByCode(sheet, code, 8);
    }

    private String cellByCode(Sheet sheet, String code, int col) {
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row != null && code.equals(row.getCell(1).getStringCellValue())) {
                return row.getCell(col).getStringCellValue();
            }
        }
        throw new AssertionError("código não encontrado: " + code);
    }

    private String adminToken() {
        return jwtService.generate(userRepository.findByEmail("admin@hamburgueria.local").orElseThrow());
    }

    private Product product(String name, String price) {
        Long categoryId = catalogAdminService.categories().getFirst().getId();
        return catalogAdminService.createProduct(categoryId, name, "desc", new BigDecimal(price), 1);
    }

    private Order conclude(PublicOrderResponse created) {
        Order order = load(created);
        orderService.updateStatus(order.getId(), OrderStatus.EM_PREPARO);
        orderService.updateStatus(order.getId(), OrderStatus.PRONTO);
        return orderService.updateStatus(order.getId(), OrderStatus.CONCLUIDO);
    }

    private PublicOrderResponse createOn(LocalDate day, PublicCreateOrderRequest request) {
        clock.fix(day.atTime(LocalTime.of(12, 0)).atZone(zoneId).toInstant());
        return orderService.createFromPublicRequest(UUID.randomUUID().toString(), request);
    }

    private Order load(PublicOrderResponse response) {
        return orderService.getByPublicCodeAndDate(response.getOrderDate(), response.getOrderCode());
    }

    private PublicCreateOrderRequest pickup(Long productId, int qty) {
        PublicCreateOrderRequest req = new PublicCreateOrderRequest();
        req.setCustomerName("Cliente Dash");
        req.setCustomerPhone("11988887777");
        req.setFulfillmentType(com.hamburgueria.domain.FulfillmentType.PICKUP);
        req.setPaymentMethod(PaymentMethod.PIX);
        PublicCreateOrderRequest.Item item = new PublicCreateOrderRequest.Item();
        item.setProductId(productId);
        item.setQuantity(qty);
        req.setItems(List.of(item));
        return req;
    }

    private PublicCreateOrderRequest withExtra(Long productId, int qty, Long extraId) {
        PublicCreateOrderRequest req = pickup(productId, qty);
        PublicCreateOrderRequest.ExtraQty extra = new PublicCreateOrderRequest.ExtraQty();
        extra.setExtraId(extraId);
        extra.setQuantity(1);
        req.getItems().getFirst().setExtras(List.of(extra));
        return req;
    }
}
