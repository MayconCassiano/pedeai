package com.hamburgueria.repository;

import com.hamburgueria.domain.OrderIdempotencyKey;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderIdempotencyRepository extends JpaRepository<OrderIdempotencyKey, String> {

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT k FROM OrderIdempotencyKey k WHERE k.idempotencyKey = :key")
    Optional<OrderIdempotencyKey> lockShareByKey(@Param("key") String key);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM OrderIdempotencyKey k WHERE k.order.id IN (SELECT o.id FROM Order o WHERE o.createdAt < :cutoff)")
    int deleteByOrderCreatedAtBefore(@Param("cutoff") Instant cutoff);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM OrderIdempotencyKey k WHERE k.order.id IN :ids")
    int deleteByOrderIds(@Param("ids") java.util.Collection<Long> ids);
}
