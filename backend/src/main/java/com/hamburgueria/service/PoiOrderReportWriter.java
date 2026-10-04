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
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class PoiOrderReportWriter implements OrderReportWriter {

    static final String EMPTY_FILTERS_MESSAGE = "Nenhum registro para os filtros selecionados";

    @Override
    public byte[] write(Report report) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = headerStyle(workbook);
            CellStyle moneyStyle = moneyStyle(workbook);
            writeOrdersSheet(workbook.createSheet("Pedidos"), report.orders(), headerStyle, moneyStyle);
            writeSummarySheet(workbook.createSheet("Resumo"), report, headerStyle, moneyStyle);
            workbook.write(out);
            out.flush();
            byte[] bytes = out.toByteArray();
            if (!isXlsx(bytes)) {
                throw new IllegalStateException("XLSX gerado é inválido");
            }
            return bytes;
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao gerar XLSX", ex);
        }
    }

    public static boolean isXlsx(byte[] bytes) {
        return bytes != null && bytes.length > 4 && bytes[0] == 'P' && bytes[1] == 'K';
    }

    private static void writeOrdersSheet(
            Sheet sheet, List<Order> orders, CellStyle headerStyle, CellStyle moneyStyle) {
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
            "Desconto",
            "Frete",
            "Total",
            "Forma de pagamento",
            "Pago",
            "Status"
        };
        writeRow(sheet, 0, headers, headerStyle, moneyStyle);
        if (orders == null || orders.isEmpty()) {
            writeRow(sheet, 1, new Object[] {EMPTY_FILTERS_MESSAGE}, null, moneyStyle);
        } else {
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
                            money(order.getDiscountAmount()),
                            money(order.getDeliveryFee()),
                            money(order.getTotal()),
                            order.getPaymentMethod() == null ? "" : order.getPaymentMethod().name(),
                            order.isPaymentPaid() ? "Sim" : "Não",
                            order.getStatus() == null ? "" : order.getStatus().name()
                        },
                        null,
                        moneyStyle);
            }
        }
        int[] widths = {14, 18, 22, 16, 20, 36, 28, 14, 24, 12, 12, 12, 12, 18, 10, 14};
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
        }
        sheet.createFreezePane(0, 1);
    }

    private static void writeSummarySheet(
            Sheet sheet, Report report, CellStyle headerStyle, CellStyle moneyStyle) {
        int row = 0;
        writeRow(
                sheet,
                row++,
                new Object[] {"Período", report.period().from() + " a " + report.period().to()},
                headerStyle,
                moneyStyle);
        writeRow(sheet, row++, new Object[] {"Total de pedidos concluídos", report.completedCount()}, null, moneyStyle);
        writeRow(sheet, row++, new Object[] {"Valor recebido", money(report.receivedAmount())}, null, moneyStyle);
        writeRow(sheet, row++, new Object[] {"Ticket médio", money(report.averageTicket())}, null, moneyStyle);
        row++;
        writeRow(sheet, row++, new Object[] {"Produtos mais vendidos", "Unidades"}, headerStyle, moneyStyle);
        List<SalesDtos.ProductSold> products = report.topProducts() == null ? List.of() : report.topProducts();
        if (products.isEmpty()) {
            writeRow(sheet, row, new Object[] {EMPTY_FILTERS_MESSAGE}, null, moneyStyle);
        } else {
            for (SalesDtos.ProductSold product : products) {
                writeRow(sheet, row++, new Object[] {product.productName(), product.quantity()}, null, moneyStyle);
            }
        }
        sheet.setColumnWidth(0, 40 * 256);
        sheet.setColumnWidth(1, 18 * 256);
    }

    private static void writeRow(
            Sheet sheet, int index, Object[] values, CellStyle headerStyle, CellStyle moneyStyle) {
        Row row = sheet.createRow(index);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            Object value = values[i];
            if (headerStyle != null) {
                cell.setCellStyle(headerStyle);
            }
            if (value == null) {
                cell.setCellValue("");
            } else if (value instanceof BigDecimal decimal) {
                cell.setCellValue(decimal.doubleValue());
                cell.setCellStyle(moneyStyle);
            } else if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else {
                cell.setCellValue(String.valueOf(value));
            }
        }
    }

    private static CellStyle headerStyle(XSSFWorkbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        return style;
    }

    private static CellStyle moneyStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setDataFormat(workbook.createDataFormat().getFormat("0.00"));
        return style;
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

    private static List<OrderItem> itemsOf(Order order) {
        return order.getItems() == null ? List.of() : order.getItems();
    }

    private static String productNames(Order order) {
        return itemsOf(order).stream().map(OrderItem::getProductName).collect(Collectors.joining("; "));
    }

    private static String quantities(Order order) {
        return itemsOf(order).stream()
                .map(item -> String.valueOf(item.getQuantity()))
                .collect(Collectors.joining("; "));
    }

    private static String extras(Order order) {
        List<String> lines = new ArrayList<>();
        for (OrderItem item : itemsOf(order)) {
            if (item.getExtras() == null) {
                continue;
            }
            for (OrderItemExtra extra : item.getExtras()) {
                lines.add(extra.getExtraName() + " x" + extra.getQuantity());
            }
        }
        return String.join("; ", lines);
    }

    private static BigDecimal money(BigDecimal value) {
        return SalesDashboardService.money(value);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
