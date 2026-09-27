package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.PaymentMethod;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class WhatsAppMessageBuilderTest {

    @Test
    void messageContainsIntentionAndNeverPaidLanguage() {
        Order order = new Order();
        order.setPublicCode("0001");
        order.setFulfillmentType(FulfillmentType.PICKUP);
        order.setCustomerName("Ana");
        order.setCustomerPhone("11999999999");
        order.setPaymentMethod(PaymentMethod.PIX);
        order.setSubtotal(new BigDecimal("30.00"));
        order.setDeliveryFee(BigDecimal.ZERO);
        order.setTotal(new BigDecimal("30.00"));
        OrderItem item = new OrderItem();
        item.setProductName("Classic");
        item.setQuantity(1);
        item.setUnitPrice(new BigDecimal("30.00"));
        order.addItem(item);

        String message = WhatsAppMessageBuilder.buildMessage(order);
        String url = WhatsAppMessageBuilder.buildUrl("+5511999999999", message);

        assertThat(message).contains("intenção informada");
        assertThat(message.toLowerCase()).doesNotContain("pago", "cobrança", "pagamento confirmado");
        assertThat(url).startsWith("https://wa.me/5511999999999?text=");
    }
}
