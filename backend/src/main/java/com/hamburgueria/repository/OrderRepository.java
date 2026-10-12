package com.hamburgueria.repository;

import com.hamburgueria.domain.Order;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {
    @Query("""
            SELECT o FROM Order o
            WHERE o.publicCode = :publicCode
              AND o.orderDate = :orderDate
              AND o.store.legacy = true
            """)
    Optional<Order> findByPublicCodeAndOrderDate(
            @Param("publicCode") String publicCode, @Param("orderDate") LocalDate orderDate);

    Optional<Order> findByStore_IdAndPublicCodeAndOrderDate(Long storeId, String publicCode, LocalDate orderDate);

    List<Order> findByStore_LegacyTrueOrderByIdAsc();

    List<Order> findByStore_IdOrderByIdAsc(Long storeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> lockById(@Param("id") Long id);

    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.id = :id")
    Optional<Order> findByIdWithItems(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Order o WHERE o.createdAt < :cutoff")
    int deleteCreatedBefore(@Param("cutoff") Instant cutoff);

    @Query(
            """
            SELECT COUNT(o) FROM Order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.store.legacy = true
              AND o.orderDate >= :from AND o.orderDate <= :to
            """)
    long countCompleted(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT COALESCE(SUM(o.total), 0) FROM Order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.store.legacy = true
              AND o.orderDate >= :from AND o.orderDate <= :to
            """)
    BigDecimal sumCompletedTotals(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT COALESCE(SUM(o.total), 0) FROM Order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.paymentPaid = true
              AND o.store.legacy = true
              AND o.orderDate >= :from AND o.orderDate <= :to
            """)
    BigDecimal sumReceivedTotals(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT o.orderDate, COALESCE(SUM(o.total), 0)
            FROM Order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.store.legacy = true
              AND o.orderDate >= :from AND o.orderDate <= :to
            GROUP BY o.orderDate
            ORDER BY o.orderDate
            """)
    List<Object[]> dailyCompletedTotals(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT i.productName, SUM(i.quantity)
            FROM OrderItem i JOIN i.order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.store.legacy = true
              AND o.orderDate >= :from AND o.orderDate <= :to
            GROUP BY i.productName
            ORDER BY SUM(i.quantity) DESC, i.productName ASC
            """)
    List<Object[]> topSoldProducts(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT o FROM Order o
            WHERE o.store.legacy = true
              AND o.orderDate >= :from AND o.orderDate <= :to
              AND o.status IN (
                  com.hamburgueria.domain.OrderStatus.CONCLUIDO,
                  com.hamburgueria.domain.OrderStatus.CANCELADO)
            ORDER BY o.orderDate ASC, o.publicCode ASC
            """)
    List<Order> findDeletableByPeriod(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.id IN :ids")
    List<Order> findWithLinesByIdIn(@Param("ids") Collection<Long> ids);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Order o WHERE o.store.id = :storeId AND o.createdAt < :cutoff")
    int deleteByStoreIdAndCreatedAtBefore(@Param("storeId") Long storeId, @Param("cutoff") Instant cutoff);

    @Query(
            """
            SELECT COUNT(o) FROM Order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.store.id = :storeId
              AND o.orderDate >= :from AND o.orderDate <= :to
            """)
    long countCompletedByStore(
            @Param("storeId") Long storeId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT COALESCE(SUM(o.total), 0) FROM Order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.store.id = :storeId
              AND o.orderDate >= :from AND o.orderDate <= :to
            """)
    BigDecimal sumCompletedTotalsByStore(
            @Param("storeId") Long storeId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT COALESCE(SUM(o.total), 0) FROM Order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.paymentPaid = true
              AND o.store.id = :storeId
              AND o.orderDate >= :from AND o.orderDate <= :to
            """)
    BigDecimal sumReceivedTotalsByStore(
            @Param("storeId") Long storeId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT o.orderDate, COALESCE(SUM(o.total), 0)
            FROM Order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.store.id = :storeId
              AND o.orderDate >= :from AND o.orderDate <= :to
            GROUP BY o.orderDate
            ORDER BY o.orderDate
            """)
    List<Object[]> dailyCompletedTotalsByStore(
            @Param("storeId") Long storeId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT i.productName, SUM(i.quantity)
            FROM OrderItem i JOIN i.order o
            WHERE o.status = com.hamburgueria.domain.OrderStatus.CONCLUIDO
              AND o.store.id = :storeId
              AND o.orderDate >= :from AND o.orderDate <= :to
            GROUP BY i.productName
            ORDER BY SUM(i.quantity) DESC, i.productName ASC
            """)
    List<Object[]> topSoldProductsByStore(
            @Param("storeId") Long storeId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(
            """
            SELECT o FROM Order o
            WHERE o.store.id = :storeId
              AND o.orderDate >= :from AND o.orderDate <= :to
              AND o.status IN (
                  com.hamburgueria.domain.OrderStatus.CONCLUIDO,
                  com.hamburgueria.domain.OrderStatus.CANCELADO)
            ORDER BY o.orderDate ASC, o.publicCode ASC
            """)
    List<Order> findDeletableByStoreAndPeriod(
            @Param("storeId") Long storeId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
