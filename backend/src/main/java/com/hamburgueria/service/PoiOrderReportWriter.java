package com.hamburgueria.service;

import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.OrderItemExtra;
import com.hamburgueria.web.dto.SalesDtos;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class PoiOrderReportWriter implements OrderReportWriter {

    @Override
    public byte[] write(Report report) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            writeOrdersSheet(workbook.createSheet("Pedidos"), report.orders());
            writeSummarySheet(workbook.createSheet("Resumo"), report);
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao gerar XLSX", ex);
        }
    }

    private static void writeOrdersSheet(Sheet sheet, List<Order> orders) {
        String[] headers = {
            "Data",
            "Código do pedido",
            "Cliente",
            "Telefone",
            "Tipo de atendimento",
            "Endereço",
            "Produtos",
            "Quantidades",
            "Extras",
            "Subtotal",
            "Frete",
            "Total",
            "Forma de pagamento",
            "Pago",
            "Status"
        };
        writeRow(sheet, 0, headers);
        int rowIndex = 1;
        for (Order order : orders) {
            writeRow(
                    sheet,
                    rowIndex++,
                    new Object[] {
                        order.getOrderDate() == null ? "" : order.getOrderDate().toString(),
                        nullToEmpty(order.getPublicCode()),
                        nullToEmpty(order.getCustomerName()),
                        nullToEmpty(order.getCustomerPhone()),
                        fulfillmentLabel(order.getFulfillmentType()),
                        address(order),
                        productNames(order),
                        quantities(order),
                        extras(order),
                        money(order.getSubtotal()),
                        money(order.getDeliveryFee()),
                        money(order.getTotal()),
                        order.getPaymentMethod() == null ? "" : order.getPaymentMethod().name(),
                        order.isPaymentPaid() ? "Sim" : "Não",
                        order.getStatus() == null ? "" : order.getStatus().name()
                    });
        }
        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private static void writeSummarySheet(Sheet sheet, Report report) {
        int row = 0;
        writeRow(sheet, row++, new Object[] {"Período", report.period().from() + " a " + report.period().to()});
        writeRow(sheet, row++, new Object[] {"Total de pedidos concluídos", report.completedCount()});
        writeRow(sheet, row++, new Object[] {"Valor recebido", money(report.receivedAmount())});
        writeRow(sheet, row++, new Object[] {"Ticket médio", money(report.averageTicket())});
        row++;
        writeRow(sheet, row++, new Object[] {"Produtos mais vendidos", "Unidades"});
        for (SalesDtos.ProductSold product : report.topProducts()) {
            writeRow(sheet, row++, new Object[] {product.productName(), product.quantity()});
        }
        sheet.autoSizeColumn(0);
        sheet.autoSizeColumn(1);
    }

    private static void writeRow(Sheet sheet, int index, Object[] values) {
        Row row = sheet.createRow(index);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            Object value = values[i];
            if (value == null) {
                cell.setCellValue("");
            } else if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else {
                cell.setCellValue(String.valueOf(value));
            }
        }
    }

    private static String fulfillmentLabel(FulfillmentType type) {
        if (type == FulfillmentType.DELIVERY) {
            return "Entrega";
        }
        if (type == FulfillmentType.PICKUP) {
            return "Retirada";
        }
        return "";
    }

    private static String address(Order order) {
        List<String> parts = new ArrayList<>();
        addPart(parts, order.getAddressStreet());
        addPart(parts, order.getAddressNumber());
        addPart(parts, order.getAddressComplement());
        addPart(parts, order.getAddressNeighborhood());
        addPart(parts, order.getAddressCity());
        return String.join(", ", parts);
    }

    private static void addPart(List<String> parts, String value) {
        if (value != null && !value.isBlank()) {
            parts.add(value.trim());
        }
    }

    private static String productNames(Order order) {
        return order.getItems().stream().map(OrderItem::getProductName).collect(Collectors.joining("; "));
    }

    private static String quantities(Order order) {
        return order.getItems().stream()
                .map(item -> String.valueOf(item.getQuantity()))
                .collect(Collectors.joining("; "));
    }

    private static String extras(Order order) {
        List<String> lines = new ArrayList<>();
        for (OrderItem item : order.getItems()) {
            for (OrderItemExtra extra : item.getExtras()) {
                lines.add(extra.getExtraName() + " x" + extra.getQuantity());
            }
        }
        return String.join("; ", lines);
    }

    private static String money(BigDecimal value) {
        return SalesDashboardService.money(value).toPlainString();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
