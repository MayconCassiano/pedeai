package com.hamburgueria.service;

import com.hamburgueria.domain.Order;
import com.hamburgueria.web.dto.SalesDtos;
import java.util.List;

public interface OrderReportWriter {

    record Report(
            DateRange period,
            List<Order> orders,
            long completedCount,
            java.math.BigDecimal receivedAmount,
            java.math.BigDecimal averageTicket,
            List<SalesDtos.ProductSold> topProducts) {}

    byte[] write(Report report);
}
