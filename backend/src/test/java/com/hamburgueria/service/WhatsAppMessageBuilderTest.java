package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.OrderItemExtra;
import com.hamburgueria.domain.PaymentMethod;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class WhatsAppMessageBuilderTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    @Test
    void pickupMessageIsPlainTextWithoutEmojis() {
        Order order = pickupBase();
        OrderItem item = product("Classic Burger", "25.00", 1);
        item.setNotes("Sem cebola");
        item.addExtra(extra("Bacon", "5.00", 1));
        order.addItem(item);

        String message = WhatsAppMessageBuilder.buildMessage(order, "BURG TEST", ZONE);
        String url = WhatsAppMessageBuilder.buildUrl("558199981042", message);

        assertThat(message).contains("NOVO PEDIDO \u2014 BURG TEST");
        assertThat(message).contains("PEDIDO #0001");
        assertThat(message).contains("27/09/2026 \u00e0s 14:32");
        assertThat(message).contains("CLIENTE");
        assertThat(message).contains("Nome: Maycon");
        assertThat(message).contains("Telefone: (81) 99998-1042");
        assertThat(message).contains("RETIRADA");
        assertThat(message).contains("Tipo: Retirada no local");
        assertThat(message).doesNotContain("Endere\u00e7o:");
        assertThat(message).contains("1x Classic Burger");
        assertThat(message).contains("   R$ 25,00");
        assertThat(message).contains("+ Bacon \u2014 R$ 5,00");
        assertThat(message).contains("Obs.: Sem cebola");
        assertThat(message).contains("RESUMO");
        assertThat(message).contains("Subtotal: R$ 30,00");
        assertThat(message).contains("Frete: R$ 0,00");
        assertThat(message).contains("TOTAL: R$ 30,00");
        assertThat(message).contains("Forma de pagamento: PIX");
        assertThat(message).doesNotContain("\uFFFD");
        assertThat(message).doesNotContain(new String(Character.toChars(0x1F354)));
        assertThat(message.toLowerCase()).doesNotContain("pago", "cobran\u00e7a", "pagamento confirmado", "transa\u00e7\u00e3o aprovada");
        assertThat(url).startsWith("https://wa.me/558199981042?text=");
        assertThat(url).isEqualTo("https://wa.me/558199981042?text=" + WhatsAppMessageBuilder.encodeURIComponent(message));
        assertThat(url).doesNotContain("%EF%BF%BD");
        assertThat(url).doesNotContain("%F0%9F");
        assertThat(url).doesNotContain("+");
        String encoded = url.substring(url.indexOf("text=") + 5);
        assertThat(URLDecoder.decode(encoded, StandardCharsets.UTF_8)).isEqualTo(message);
        assertThat(url).contains("%0A");
    }

    @Test
    void summaryIncludesDiscountAndFinalTotalWhenApplied() {
        Order order = pickupBase();
        order.setSubtotal(new BigDecimal("30.00"));
        order.setDiscountName("Promo");
        order.setDiscountAmount(new BigDecimal("5.00"));
        order.setDeliveryFee(new BigDecimal("8.00"));
        order.setTotal(new BigDecimal("33.00"));
        order.addItem(product("Classic Burger", "30.00", 1));

        String message = WhatsAppMessageBuilder.buildMessage(order, "BURG TEST", ZONE);
        assertThat(message).contains("Subtotal: R$ 30,00");
        assertThat(message).contains("Desconto: R$ 5,00");
        assertThat(message).contains("Frete: R$ 8,00");
        assertThat(message).contains("TOTAL: R$ 33,00");
    }

    @Test
    void simplePickupMatchesExpectedPlainTextLayout() {
        Order order = pickupBase();
        order.setCustomerName("teste mensagem");
        order.setCustomerPhone("5581984569856");
        order.setPublicCode("0008");
        order.setCreatedAt(Instant.parse("2026-09-27T18:44:00Z"));
        order.setPaymentMethod(PaymentMethod.CARTAO);
        order.setSubtotal(new BigDecimal("25.00"));
        order.setTotal(new BigDecimal("25.00"));
        order.addItem(product(new String(Character.toChars(0x1F354)) + " Cheddar Burger", "25.00", 1));

        String message = WhatsAppMessageBuilder.buildMessage(order, "Burg Test Hamburgueria", ZONE);
        String expected = String.join("\n",
                "NOVO PEDIDO \u2014 Burg Test Hamburgueria",
                WhatsAppMessageBuilder.DIVIDER,
                "PEDIDO #0008",
                "27/09/2026 \u00e0s 15:44",
                WhatsAppMessageBuilder.DIVIDER,
                "CLIENTE",
                "Nome: teste mensagem",
                "Telefone: (81) 98456-9856",
                "RETIRADA",
                "Tipo: Retirada no local",
                WhatsAppMessageBuilder.DIVIDER,
                "ITENS DO PEDIDO",
                WhatsAppMessageBuilder.DIVIDER,
                "1x Cheddar Burger",
                "   R$ 25,00",
                WhatsAppMessageBuilder.DIVIDER,
                "RESUMO",
                "Subtotal: R$ 25,00",
                "Frete: R$ 0,00",
                "TOTAL: R$ 25,00",
                "",
                "Forma de pagamento: CART\u00c3O",
                "");
        assertThat(message).isEqualTo(expected);
        assertThat(message).doesNotContain("\uFFFD");
        String url = WhatsAppMessageBuilder.buildUrl("558199981042", message);
        assertThat(url).isEqualTo("https://wa.me/558199981042?text=" + WhatsAppMessageBuilder.encodeURIComponent(message));
        assertThat(url).doesNotContain("%F0%9F");
        assertThat(url).doesNotContain("%EF%BF%BD");
        assertThat(url).doesNotContain("+");
    }

    @Test
    void encodeURIComponentKeepsAccentsAndDoesNotDoubleEncode() {
        String message = "Jos\u00e9 da Concei\u00e7\u00e3o \u00e1 \u00e3 \u00e7 \u00e9 CART\u00c3O";
        String url = WhatsAppMessageBuilder.buildUrl("558199981042", message);
        String encoded = url.substring(url.indexOf("text=") + 5);

        assertThat(url).startsWith("https://wa.me/558199981042?text=");
        assertThat(encoded).isEqualTo(WhatsAppMessageBuilder.encodeURIComponent(message));
        assertThat(encoded).contains("%C3%A1");
        assertThat(encoded).contains("%C3%A3");
        assertThat(encoded).contains("%C3%A7");
        assertThat(encoded).contains("%C3%A9");
        assertThat(encoded).doesNotContain("+");
        assertThat(encoded).doesNotContain("%EF%BF%BD");
        assertThat(encoded).doesNotContain("%F0%9F");
        assertThat(URLDecoder.decode(encoded, StandardCharsets.UTF_8)).isEqualTo(message);
        assertThat(WhatsAppMessageBuilder.encodeURIComponent(encoded)).isNotEqualTo(encoded);
    }

    @Test
    void deliveryShowsAddressAndHidesPickupCopy() {
        Order order = pickupBase();
        order.setFulfillmentType(FulfillmentType.DELIVERY);
        order.setAddressStreet("Rua Exemplo");
        order.setAddressNumber("123");
        order.setAddressComplement("Ap 2");
        order.setAddressNeighborhood("Centro");
        order.setAddressCity("Recife");
        order.setDeliveryFee(new BigDecimal("5.00"));
        order.setTotal(new BigDecimal("35.00"));
        order.addItem(product("Classic Burger", "25.00", 1));

        String message = WhatsAppMessageBuilder.buildMessage(order, "BURG TEST", ZONE);
        assertThat(message).contains("ENTREGA");
        assertThat(message).contains("Tipo: Entrega");
        assertThat(message).contains("Endere\u00e7o: Rua Exemplo, 123 \u2014 Ap 2 \u2014 Centro \u2014 Recife");
        assertThat(message).doesNotContain("Retirada no local");
        assertThat(message).contains("Frete: R$ 5,00");
    }

    @Test
    void extrasStayUnderTheProductAndQtyShowsItemSubtotal() {
        Order order = pickupBase();
        OrderItem burger = product("X-Tudo", "32.00", 2);
        burger.addExtra(extra("Cheddar", "3.00", 2));
        order.addItem(burger);

        String message = WhatsAppMessageBuilder.buildMessage(order);
        int productAt = message.indexOf("2x X-Tudo");
        int extraAt = message.indexOf("+ Cheddar x2");
        int summaryAt = message.indexOf("RESUMO");
        assertThat(productAt).isGreaterThanOrEqualTo(0);
        assertThat(extraAt).isGreaterThan(productAt);
        assertThat(extraAt).isLessThan(summaryAt);
        assertThat(message).contains("R$ 32,00 cada");
        assertThat(message).contains("Subtotal: R$ 64,00");
        assertThat(message).contains("+ Cheddar x2 \u2014 R$ 3,00 cada");
    }

    @Test
    void usesPersistedSnapshotsNotCatalogNames() {
        Order order = pickupBase();
        order.addItem(product("Nome no snapshot", "18.00", 1));
        String message = WhatsAppMessageBuilder.buildMessage(order);
        assertThat(message).contains("Nome no snapshot");
        assertThat(message).contains("R$ 18,00");
        assertThat(message).doesNotContain("Classic Burger");
    }

    @Test
    void stripsEmojisFromProductLines() {
        Order order = pickupBase();
        order.addItem(product(new String(Character.toChars(0x1F354)) + " Cheddar Burger", "25.00", 1));
        String message = WhatsAppMessageBuilder.buildMessage(order);
        assertThat(message).contains("1x Cheddar Burger");
        assertThat(message).doesNotContain(new String(Character.toChars(0x1F354)));
        assertThat(message).doesNotContain("\uFFFD");
        String url = WhatsAppMessageBuilder.buildUrl("558199981042", message);
        assertThat(url).doesNotContain("%F0%9F%8D%94");
        assertThat(url).doesNotContain("%EF%BF%BD");
    }

    @Test
    void whatsappLinkUsesStoredE164ExactlyIncluding55() {
        String url = WhatsAppMessageBuilder.buildUrl("558199981042", "Pedido 0001");
        assertThat(url).startsWith("https://wa.me/558199981042?text=");
        assertThat(url).doesNotContain("https://wa.me/8199981042");
        assertThat(url).isEqualTo("https://wa.me/558199981042?text=Pedido%200001");
    }

    private static Order pickupBase() {
        Order order = new Order();
        order.setPublicCode("0001");
        order.setOrderDate(LocalDate.of(2026, 9, 27));
        order.setCreatedAt(Instant.parse("2026-09-27T17:32:00Z"));
        order.setFulfillmentType(FulfillmentType.PICKUP);
        order.setCustomerName("Maycon");
        order.setCustomerPhone("5581999981042");
        order.setPaymentMethod(PaymentMethod.PIX);
        order.setSubtotal(new BigDecimal("30.00"));
        order.setDeliveryFee(BigDecimal.ZERO);
        order.setTotal(new BigDecimal("30.00"));
        return order;
    }

    private static OrderItem product(String name, String price, int qty) {
        OrderItem item = new OrderItem();
        item.setProductName(name);
        item.setUnitPrice(new BigDecimal(price));
        item.setQuantity(qty);
        return item;
    }

    private static OrderItemExtra extra(String name, String price, int qty) {
        OrderItemExtra extra = new OrderItemExtra();
        extra.setExtraName(name);
        extra.setUnitPrice(new BigDecimal(price));
        extra.setQuantity(qty);
        return extra;
    }
}
