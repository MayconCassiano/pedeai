package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.OrderStatus;
import com.hamburgueria.domain.PaymentMethod;
import com.hamburgueria.web.dto.SalesDtos;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class PoiOrderReportWriterTest {

    private final PoiOrderReportWriter writer = new PoiOrderReportWriter();

    @Test
    void writesOpenableXlsxWithOrderRowsWhenDataExists() throws Exception {
        Order order = sampleOrder("0042", LocalDate.of(2026, 10, 3), "22.50");
        byte[] bytes = writer.write(report(List.of(order), 1, "22.50"));
        assertThat(PoiOrderReportWriter.isXlsx(bytes)).isTrue();
        assertThat(bytes.length).isGreaterThan(200);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet pedidos = workbook.getSheet("Pedidos");
            assertThat(pedidos.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Data");
            assertThat(pedidos.getRow(0).getCell(10).getStringCellValue()).isEqualTo("Desconto");
            assertThat(pedidos.getRow(1).getCell(1).getStringCellValue()).isEqualTo("0042");
            assertThat(pedidos.getRow(1).getCell(6).getStringCellValue()).contains("X-Burger");
            assertThat(pedidos.getRow(1).getCell(12).getNumericCellValue()).isEqualTo(22.50);
            assertThat(workbook.getSheet("Resumo").getRow(1).getCell(1).getNumericCellValue()).isEqualTo(1);
        }
    }

    @Test
    void emptyFiltersStillProduceValidXlsxWithHeadersAndNotice() throws Exception {
        byte[] bytes = writer.write(report(List.of(), 0, "0.00"));
        assertThat(PoiOrderReportWriter.isXlsx(bytes)).isTrue();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet pedidos = workbook.getSheet("Pedidos");
            assertThat(pedidos.getRow(0).getCell(1).getStringCellValue()).isEqualTo("Código do pedido");
            assertThat(pedidos.getRow(1).getCell(0).getStringCellValue())
                    .isEqualTo(PoiOrderReportWriter.EMPTY_FILTERS_MESSAGE);
            assertThat(pedidos.getLastRowNum()).isEqualTo(1);
            assertThat(workbook.getSheet("Resumo").getRow(6).getCell(0).getStringCellValue())
                    .isEqualTo(PoiOrderReportWriter.EMPTY_FILTERS_MESSAGE);
        }
    }

    @Test
    void rejectsInvalidBytesAsXlsx() {
        assertThat(PoiOrderReportWriter.isXlsx(null)).isFalse();
        assertThat(PoiOrderReportWriter.isXlsx(new byte[0])).isFalse();
        assertThat(PoiOrderReportWriter.isXlsx("{\"message\":\"erro\"}".getBytes())).isFalse();
    }

    @Test
    void writeFailureIsNotDisguisedAsValidWorkbook() {
        assertThatThrownBy(() -> writer.write(null)).isInstanceOf(IllegalStateException.class);
    }

    private static OrderReportWriter.Report report(List<Order> orders, long completed, String received) {
        return new OrderReportWriter.Report(
                DateRange.parse("2026-10-01", "2026-10-03"),
                orders,
                completed,
                new BigDecimal(received),
                completed == 0 ? BigDecimal.ZERO : new BigDecimal(received),
                completed == 0
                        ? List.of()
                        : List.of(new SalesDtos.ProductSold("X-Burger", 1)));
    }

    private static Order sampleOrder(String code, LocalDate day, String total) {
        Order order = new Order();
        order.setPublicCode(code);
        order.setOrderDate(day);
        order.setCustomerName("Cliente");
        order.setCustomerPhone("11988887777");
        order.setFulfillmentType(FulfillmentType.PICKUP);
        order.setPaymentMethod(PaymentMethod.PIX);
        order.setPaymentPaid(true);
        order.setStatus(OrderStatus.CONCLUIDO);
        order.setSubtotal(new BigDecimal(total));
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setDeliveryFee(BigDecimal.ZERO);
        order.setTotal(new BigDecimal(total));
        OrderItem item = new OrderItem();
        item.setProductName("X-Burger");
        item.setQuantity(1);
        item.setUnitPrice(new BigDecimal(total));
        order.getItems().add(item);
        return order;
    }
}
