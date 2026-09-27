package com.hamburgueria.repository;

import com.hamburgueria.domain.OrderDailySequence;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderDailySequenceRepository extends JpaRepository<OrderDailySequence, LocalDate> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM OrderDailySequence s WHERE s.orderDate = :date")
    Optional<OrderDailySequence> lockByDate(@Param("date") LocalDate date);
}
