package com.hamburgueria.repository;

import com.hamburgueria.domain.OrderIdempotencyKey;
import com.hamburgueria.domain.OrderIdempotencyKeyId;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderIdempotencyRepository extends JpaRepository<OrderIdempotencyKey, OrderIdempotencyKeyId> {

    Optional<OrderIdempotencyKey> findByIdempotencyKey(String idempotencyKey);

    Optional<OrderIdempotencyKey> findByStoreIdAndIdempotencyKey(Long storeId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT k FROM OrderIdempotencyKey k WHERE k.storeId = :storeId AND k.idempotencyKey = :key")
    Optional<OrderIdempotencyKey> lockShareByStoreAndKey(@Param("storeId") Long storeId, @Param("key") String key);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM OrderIdempotencyKey k WHERE k.order.id IN (SELECT o.id FROM Order o WHERE o.createdAt < :cutoff)")
    int deleteByOrderCreatedAtBefore(@Param("cutoff") Instant cutoff);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM OrderIdempotencyKey k WHERE k.order.id IN :ids")
    int deleteByOrderIds(@Param("ids") java.util.Collection<Long> ids);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            """
            DELETE FROM OrderIdempotencyKey k
            WHERE k.storeId = :storeId
              AND k.order.id IN (
                  SELECT o.id FROM Order o
                  WHERE o.store.id = :storeId AND o.createdAt < :cutoff)
            """)
    int deleteByStoreAndOrderCreatedBefore(@Param("storeId") Long storeId, @Param("cutoff") Instant cutoff);
}
