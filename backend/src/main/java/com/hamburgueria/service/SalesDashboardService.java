package com.hamburgueria.service;

import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.web.dto.SalesDtos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesDashboardService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final OrderRepository orderRepository;

    public SalesDashboardService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public SalesDtos.SalesDashboard dashboard(DateRange period) {
        long totalOrders = orderRepository.countCompleted(period.from(), period.to());
        BigDecimal revenue = money(orderRepository.sumCompletedTotals(period.from(), period.to()));
        BigDecimal received = money(orderRepository.sumReceivedTotals(period.from(), period.to()));
        BigDecimal averageTicket = averageTicket(revenue, totalOrders);
        return new SalesDtos.SalesDashboard(
                period.from().toString(),
                period.to().toString(),
                totalOrders,
                received,
                averageTicket,
                dailySales(period, totalOrders),
                topProducts(period));
    }

    @Transactional(readOnly = true)
    public SalesDtos.SalesDashboard dashboard(Store store, DateRange period) {
        Long storeId = store.getId();
        long totalOrders = orderRepository.countCompletedByStore(storeId, period.from(), period.to());
        BigDecimal revenue = money(orderRepository.sumCompletedTotalsByStore(storeId, period.from(), period.to()));
        BigDecimal received = money(orderRepository.sumReceivedTotalsByStore(storeId, period.from(), period.to()));
        BigDecimal averageTicket = averageTicket(revenue, totalOrders);
        return new SalesDtos.SalesDashboard(
                period.from().toString(),
                period.to().toString(),
                totalOrders,
                received,
                averageTicket,
                dailySales(storeId, period, totalOrders),
                topProducts(storeId, period));
    }

    static BigDecimal averageTicket(BigDecimal completedRevenue, long completedCount) {
        if (completedCount <= 0) {
            return ZERO;
        }
        return money(completedRevenue).divide(BigDecimal.valueOf(completedCount), 2, RoundingMode.HALF_UP);
    }

    private List<SalesDtos.DailySale> dailySales(DateRange period, long completedCount) {
        if (completedCount <= 0) {
            return List.of();
        }
        Map<LocalDate, BigDecimal> byDay = new LinkedHashMap<>();
        for (Object[] row : orderRepository.dailyCompletedTotals(period.from(), period.to())) {
            byDay.put((LocalDate) row[0], money(row[1]));
        }
        List<SalesDtos.DailySale> days = new ArrayList<>();
        for (LocalDate day = period.from(); !day.isAfter(period.to()); day = day.plusDays(1)) {
            days.add(new SalesDtos.DailySale(day.toString(), byDay.getOrDefault(day, ZERO)));
        }
        return days;
    }

    private List<SalesDtos.DailySale> dailySales(Long storeId, DateRange period, long completedCount) {
        if (completedCount <= 0) {
            return List.of();
        }
        Map<LocalDate, BigDecimal> byDay = new LinkedHashMap<>();
        for (Object[] row : orderRepository.dailyCompletedTotalsByStore(storeId, period.from(), period.to())) {
            byDay.put((LocalDate) row[0], money(row[1]));
        }
        List<SalesDtos.DailySale> days = new ArrayList<>();
        for (LocalDate day = period.from(); !day.isAfter(period.to()); day = day.plusDays(1)) {
            days.add(new SalesDtos.DailySale(day.toString(), byDay.getOrDefault(day, ZERO)));
        }
        return days;
    }

    private List<SalesDtos.ProductSold> topProducts(DateRange period) {
        return productRows(orderRepository.topSoldProducts(period.from(), period.to()));
    }

    private List<SalesDtos.ProductSold> topProducts(Long storeId, DateRange period) {
        return productRows(orderRepository.topSoldProductsByStore(storeId, period.from(), period.to()));
    }

    private static List<SalesDtos.ProductSold> productRows(List<Object[]> rows) {
        List<SalesDtos.ProductSold> products = new ArrayList<>();
        for (Object[] row : rows) {
            products.add(new SalesDtos.ProductSold(String.valueOf(row[0]), ((Number) row[1]).longValue()));
        }
        return products;
    }

    static BigDecimal money(Object value) {
        if (value == null) {
            return ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.setScale(2, RoundingMode.HALF_UP);
        }
        return new BigDecimal(value.toString()).setScale(2, RoundingMode.HALF_UP);
    }
}
