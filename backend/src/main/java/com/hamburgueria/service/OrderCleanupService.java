package com.hamburgueria.service;

import com.hamburgueria.repository.OrderIdempotencyRepository;
import com.hamburgueria.repository.OrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderCleanupService {

    private static final Logger log = LoggerFactory.getLogger(OrderCleanupService.class);

    private final Clock clock;
    private final OrderRepository orderRepository;
    private final OrderIdempotencyRepository orderIdempotencyRepository;
    private final int retentionDays;

    public OrderCleanupService(
            Clock clock,
            OrderRepository orderRepository,
            OrderIdempotencyRepository orderIdempotencyRepository,
            @Value("${app.orders.retention-days}") int retentionDays) {
        this.clock = clock;
        this.orderRepository = orderRepository;
        this.orderIdempotencyRepository = orderIdempotencyRepository;
        this.retentionDays = retentionDays;
    }

    @Transactional
    @Scheduled(cron = "${app.orders.cleanup-cron}", zone = "${app.timezone}")
    public int purgeExpiredOrders() {
        Instant cutoff = clock.instant().minus(retentionDays, ChronoUnit.DAYS);
        int keys = orderIdempotencyRepository.deleteByOrderCreatedAtBefore(cutoff);
        int orders = orderRepository.deleteCreatedBefore(cutoff);
        log.info(
                "Order cleanup removed {} order(s) and {} idempotency key(s) older than {} days (cutoff={})",
                orders,
                keys,
                retentionDays,
                cutoff);
        return orders;
    }
}
