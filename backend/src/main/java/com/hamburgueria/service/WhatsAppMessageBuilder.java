package com.hamburgueria.service;

import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.OrderItemExtra;
import com.hamburgueria.domain.PaymentMethod;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class WhatsAppMessageBuilder {

    private WhatsAppMessageBuilder() {
    }

    public static String buildMessage(Order order) {
        StringBuilder sb = new StringBuilder();
        sb.append("Pedido ").append(order.getPublicCode()).append('\n');
        if (order.getFulfillmentType() == FulfillmentType.DELIVERY) {
            sb.append("Tipo: Entrega\n");
        } else {
            sb.append("Tipo: Retirada no local\n");
        }
        sb.append("Cliente: ").append(order.getCustomerName()).append('\n');
        sb.append("Telefone: ").append(order.getCustomerPhone()).append('\n');
        sb.append("Itens:\n");
        for (OrderItem item : order.getItems()) {
            sb.append("- ")
                    .append(item.getProductName())
                    .append(" x")
                    .append(item.getQuantity())
                    .append(" (R$ ")
                    .append(money(item.getUnitPrice()))
                    .append(")\n");
            for (OrderItemExtra extra : item.getExtras()) {
                sb.append("  + ")
                        .append(extra.getExtraName())
                        .append(" x")
                        .append(extra.getQuantity())
                        .append(" (R$ ")
                        .append(money(extra.getUnitPrice()))
                        .append(")\n");
            }
            if (item.getNotes() != null && !item.getNotes().isBlank()) {
                sb.append("  Obs: ").append(item.getNotes()).append('\n');
            }
        }
        sb.append("Subtotal: R$ ").append(money(order.getSubtotal())).append('\n');
        sb.append("Taxa de entrega: R$ ").append(money(order.getDeliveryFee())).append('\n');
        sb.append("Total: R$ ").append(money(order.getTotal())).append('\n');
        sb.append("Forma de pagamento (intenção informada): ")
                .append(label(order.getPaymentMethod()))
                .append('\n');
        if (order.getFulfillmentType() == FulfillmentType.PICKUP) {
            sb.append("Retirada no local");
        } else {
            sb.append("Endereço: ")
                    .append(nullToEmpty(order.getAddressStreet()))
                    .append(", ")
                    .append(nullToEmpty(order.getAddressNumber()));
            if (order.getAddressComplement() != null && !order.getAddressComplement().isBlank()) {
                sb.append(" - ").append(order.getAddressComplement());
            }
            sb.append(" - ")
                    .append(nullToEmpty(order.getAddressNeighborhood()))
                    .append(" - ")
                    .append(nullToEmpty(order.getAddressCity()));
        }
        return sb.toString();
    }

    public static String buildUrl(String e164, String message) {
        String digits = e164 == null ? "" : e164.replace("+", "").replaceAll("\\s", "");
        String encoded = URLEncoder.encode(message, StandardCharsets.UTF_8).replace("+", "%20");
        return "https://wa.me/" + digits + "?text=" + encoded;
    }

    private static String label(PaymentMethod method) {
        return switch (method) {
            case PIX -> "PIX";
            case DINHEIRO -> "Dinheiro";
            case CARTAO -> "Cartão";
        };
    }

    private static String money(BigDecimal value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
