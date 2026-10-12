package com.hamburgueria.service;

import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.OrderIdempotencyRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.repository.StoreRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OrderCleanupService {

    private static final Logger log = LoggerFactory.getLogger(OrderCleanupService.class);

    private final Clock clock;
    private final OrderRepository orderRepository;
    private final OrderIdempotencyRepository orderIdempotencyRepository;
    private final StoreRepository storeRepository;
    private final TransactionTemplate transactionTemplate;
    private final int retentionDays;

    public OrderCleanupService(
            Clock clock,
            OrderRepository orderRepository,
            OrderIdempotencyRepository orderIdempotencyRepository,
            StoreRepository storeRepository,
            PlatformTransactionManager transactionManager,
            @Value("${app.orders.retention-days}") int retentionDays) {
        this.clock = clock;
        this.orderRepository = orderRepository;
        this.orderIdempotencyRepository = orderIdempotencyRepository;
        this.storeRepository = storeRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.retentionDays = retentionDays;
    }

    @Scheduled(cron = "${app.orders.cleanup-cron}", zone = "${app.timezone}")
    public int purgeExpiredOrders() {
        Instant cutoff = clock.instant().minus(retentionDays, ChronoUnit.DAYS);
        int orders = 0;
        int keys = 0;
        int failedStores = 0;
        for (Store store : storeRepository.findAll()) {
            Long storeId = store.getId();
            try {
                int[] removed = transactionTemplate.execute(status -> purgeStore(storeId, cutoff));
                if (removed != null) {
                    orders += removed[0];
                    keys += removed[1];
                }
            } catch (RuntimeException ex) {
                failedStores++;
                log.error("Order cleanup failed for store {}", storeId, ex);
            }
        }
        log.info(
                "Order cleanup removed {} order(s) and {} idempotency key(s) older than {} days (cutoff={}, failedStores={})",
                orders,
                keys,
                retentionDays,
                cutoff,
                failedStores);
        return orders;
    }

    private int[] purgeStore(Long storeId, Instant cutoff) {
        int removedKeys = orderIdempotencyRepository.deleteByStoreAndOrderCreatedBefore(storeId, cutoff);
        int removedOrders = orderRepository.deleteByStoreIdAndCreatedAtBefore(storeId, cutoff);
        return new int[] {removedOrders, removedKeys};
    }
}
