package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class SalesDashboardServiceTest {

    @Test
    void averageTicketUsesCompletedRevenueDividedByCompletedCount() {
        assertThat(SalesDashboardService.averageTicket(new BigDecimal("90.00"), 3))
                .isEqualByComparingTo("30.00");
    }

    @Test
    void averageTicketIsZeroWhenThereAreNoCompletedOrders() {
        assertThat(SalesDashboardService.averageTicket(new BigDecimal("40.00"), 0))
                .isEqualByComparingTo("0.00");
    }
}
