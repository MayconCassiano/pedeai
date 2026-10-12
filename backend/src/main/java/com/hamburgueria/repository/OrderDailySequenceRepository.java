package com.hamburgueria.repository;

import com.hamburgueria.domain.OrderDailySequence;
import com.hamburgueria.domain.OrderDailySequenceId;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderDailySequenceRepository extends JpaRepository<OrderDailySequence, OrderDailySequenceId> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM OrderDailySequence s WHERE s.storeId = :storeId AND s.orderDate = :date")
    Optional<OrderDailySequence> lockByStoreAndDate(@Param("storeId") Long storeId, @Param("date") LocalDate date);
}
