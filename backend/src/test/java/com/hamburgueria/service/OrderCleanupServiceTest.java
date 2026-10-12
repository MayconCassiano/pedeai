package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.OrderIdempotencyRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.repository.StoreRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

class OrderCleanupServiceTest {

    @Test
    void failureOnOneStoreStillCleansTheOthers() {
        OrderRepository orders = mock(OrderRepository.class);
        OrderIdempotencyRepository keys = mock(OrderIdempotencyRepository.class);
        StoreRepository stores = mock(StoreRepository.class);
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        Store first = store(1L);
        Store second = store(2L);
        when(stores.findAll()).thenReturn(List.of(first, second));
        when(keys.deleteByStoreAndOrderCreatedBefore(eq(1L), any())).thenThrow(new RuntimeException("falha"));
        when(keys.deleteByStoreAndOrderCreatedBefore(eq(2L), any())).thenReturn(1);
        when(orders.deleteByStoreIdAndCreatedAtBefore(eq(2L), any())).thenReturn(3);

        Clock clock = Clock.fixed(Instant.parse("2026-10-11T15:00:00Z"), ZoneOffset.UTC);
        OrderCleanupService service =
                new OrderCleanupService(clock, orders, keys, stores, transactions, 7);

        assertThat(service.purgeExpiredOrders()).isEqualTo(3);
        verify(orders, never()).deleteByStoreIdAndCreatedAtBefore(eq(1L), any());
        verify(orders).deleteByStoreIdAndCreatedAtBefore(eq(2L), eq(Instant.parse("2026-10-04T15:00:00Z")));
    }

    private static Store store(long id) {
        Store store = mock(Store.class);
        when(store.getId()).thenReturn(id);
        return store;
    }
}