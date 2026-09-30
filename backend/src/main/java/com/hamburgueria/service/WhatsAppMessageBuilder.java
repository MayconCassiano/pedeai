package com.hamburgueria.service;

import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.OrderItemExtra;
import com.hamburgueria.domain.PaymentMethod;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class WhatsAppMessageBuilder {

    static final String DIVIDER = "\u2501".repeat(18);
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy '\u00e0s' HH:mm");
    private static final String HEX = "0123456789ABCDEF";

    private WhatsAppMessageBuilder() {
    }

    public static String buildMessage(Order order) {
        return buildMessage(order, "BURG TEST", DEFAULT_ZONE);
    }

    public static String buildMessage(Order order, String storeName, ZoneId zoneId) {
        String brand = blankToDefault(storeName, "BURG TEST");
        ZoneId zone = zoneId == null ? DEFAULT_ZONE : zoneId;
        StringBuilder sb = new StringBuilder();
        sb.append("NOVO PEDIDO \u2014 ").append(brand).append('\n');
        sb.append(DIVIDER).append('\n');
        sb.append("PEDIDO #").append(nullToEmpty(order.getPublicCode())).append('\n');
        sb.append(formatWhen(order, zone)).append('\n');
        sb.append(DIVIDER).append('\n');
        sb.append("CLIENTE\n");
        sb.append("Nome: ").append(visibleText(order.getCustomerName())).append('\n');
        sb.append("Telefone: ").append(WhatsAppE164.formatForDisplay(order.getCustomerPhone())).append('\n');

        if (order.getFulfillmentType() == FulfillmentType.DELIVERY) {
            sb.append("ENTREGA\n");
            sb.append("Tipo: Entrega\n");
            sb.append("Endereço: ").append(formatAddress(order)).append('\n');
        } else {
            sb.append("RETIRADA\n");
            sb.append("Tipo: Retirada no local\n");
        }

        sb.append(DIVIDER).append('\n');
        sb.append("ITENS DO PEDIDO\n");
        sb.append(DIVIDER).append('\n');
        appendItems(sb, order);
        sb.append(DIVIDER).append('\n');
        sb.append("RESUMO\n");
        sb.append("Subtotal: ").append(money(order.getSubtotal())).append('\n');
        if (order.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            sb.append("Desconto: ").append(money(order.getDiscountAmount())).append('\n');
        }
        sb.append("Frete: ").append(money(order.getDeliveryFee())).append('\n');
        sb.append("TOTAL: ").append(money(order.getTotal())).append("\n\n");
        sb.append("Forma de pagamento: ").append(label(order.getPaymentMethod())).append('\n');
        return sb.toString();
    }

    public static String buildUrl(String e164, String message) {
        String digits = WhatsAppE164.digitsOnly(e164);
        String text = message == null ? "" : message;
        return "https://wa.me/" + digits + "?text=" + encodeURIComponent(text);
    }

    static String encodeURIComponent(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        StringBuilder encoded = new StringBuilder(bytes.length * 3);
        for (byte raw : bytes) {
            int code = raw & 0xFF;
            if (isEncodeUriComponentUnescaped(code)) {
                encoded.append((char) code);
            } else {
                encoded.append('%');
                encoded.append(HEX.charAt(code >> 4));
                encoded.append(HEX.charAt(code & 0x0F));
            }
        }
        return encoded.toString();
    }

    private static boolean isEncodeUriComponentUnescaped(int code) {
        return (code >= 'A' && code <= 'Z')
                || (code >= 'a' && code <= 'z')
                || (code >= '0' && code <= '9')
                || code == '-'
                || code == '_'
                || code == '.'
                || code == '!'
                || code == '~'
                || code == '*'
                || code == '\''
                || code == '('
                || code == ')';
    }

    private static void appendItems(StringBuilder sb, Order order) {
        if (order.getItems() == null) {
            return;
        }
        boolean first = true;
        for (OrderItem item : order.getItems()) {
            if (!first) {
                sb.append('\n');
            }
            first = false;
            int qty = Math.max(1, item.getQuantity());
            BigDecimal unit = safe(item.getUnitPrice());
            sb.append(qty).append("x ").append(visibleText(item.getProductName())).append('\n');
            if (qty > 1) {
                sb.append("   ").append(money(unit)).append(" cada\n");
                sb.append("   Subtotal: ").append(money(unit.multiply(BigDecimal.valueOf(qty)))).append('\n');
            } else {
                sb.append("   ").append(money(unit)).append('\n');
            }
            if (item.getExtras() != null && !item.getExtras().isEmpty()) {
                sb.append('\n');
                for (OrderItemExtra extra : item.getExtras()) {
                    int extraQty = Math.max(1, extra.getQuantity());
                    sb.append("   + ").append(visibleText(extra.getExtraName()));
                    if (extraQty > 1) {
                        sb.append(" x").append(extraQty);
                    }
                    sb.append(" — ").append(money(safe(extra.getUnitPrice())));
                    if (extraQty > 1) {
                        sb.append(" cada");
                    }
                    sb.append('\n');
                }
            }
            if (item.getNotes() != null && !item.getNotes().isBlank()) {
                sb.append('\n');
                sb.append("   Obs.: ").append(item.getNotes().trim()).append('\n');
            }
        }
    }

    private static String formatAddress(Order order) {
        StringBuilder address = new StringBuilder();
        address.append(nullToEmpty(order.getAddressStreet()));
        if (!isBlank(order.getAddressNumber())) {
            if (!address.isEmpty()) {
                address.append(", ");
            }
            address.append(order.getAddressNumber().trim());
        }
        if (!isBlank(order.getAddressComplement())) {
            address.append(" — ").append(order.getAddressComplement().trim());
        }
        if (!isBlank(order.getAddressNeighborhood())) {
            address.append(" — ").append(order.getAddressNeighborhood().trim());
        }
        if (!isBlank(order.getAddressCity())) {
            address.append(" — ").append(order.getAddressCity().trim());
        }
        return address.toString();
    }

    private static String formatWhen(Order order, ZoneId zone) {
        if (order.getCreatedAt() != null) {
            return DATE_TIME.format(ZonedDateTime.ofInstant(order.getCreatedAt(), zone));
        }
        LocalDate date = order.getOrderDate();
        if (date != null) {
            return DATE_TIME.format(date.atStartOfDay(zone));
        }
        return DATE_TIME.format(Instant.now().atZone(zone));
    }

    private static String label(PaymentMethod method) {
        if (method == null) {
            return "";
        }
        return switch (method) {
            case PIX -> "PIX";
            case DINHEIRO -> "DINHEIRO";
            case CARTAO -> "CARTÃO";
        };
    }

    private static String money(BigDecimal value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.forLanguageTag("pt-BR"));
        DecimalFormat format = new DecimalFormat("R$ #,##0.00", symbols);
        return format.format(safe(value));
    }

    private static BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    static String visibleText(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(raw.length());
        raw.codePoints().forEach(codePoint -> {
            if (!isEmojiOrReplacement(codePoint)) {
                out.appendCodePoint(codePoint);
            }
        });
        return out.toString().replaceAll(" +", " ").strip();
    }

    private static boolean isEmojiOrReplacement(int codePoint) {
        return codePoint == 0xFFFD
                || codePoint == 0xFE0F
                || codePoint == 0xFE0E
                || codePoint == 0x200D
                || (codePoint >= 0x1F300 && codePoint <= 0x1FAFF)
                || (codePoint >= 0x2600 && codePoint <= 0x27BF);
    }

    private static String blankToDefault(String value, String fallback) {
        return isBlank(value) ? fallback : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
