package com.hamburgueria.web.dto;

import java.math.BigDecimal;
import java.util.List;

public class SalesDtos {

    public record DailySale(String date, BigDecimal amount) {}

    public record ProductSold(String productName, long quantity) {}

    public record SalesDashboard(
            String from,
            String to,
            long totalOrders,
            BigDecimal receivedAmount,
            BigDecimal averageTicket,
            List<DailySale> dailySales,
            List<ProductSold> topProducts) {}

    public record HistoryPreview(String from, String to, long count) {}

    public record HistoryDeleted(long deleted) {}
}
