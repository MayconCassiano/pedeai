package com.hamburgueria.repository;

import com.hamburgueria.domain.Product;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByCategoryIdOrderBySortOrderAscIdAsc(Long categoryId);

    List<Product> findByCategoryIdInOrderBySortOrderAscIdAsc(Collection<Long> categoryIds);

    List<Product> findByAvailableTrueOrderBySortOrderAscIdAsc();

    List<Product> findByStore_IdOrderBySortOrderAscIdAsc(Long storeId);

    Optional<Product> findByIdAndStore_Id(Long id, Long storeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> lockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id AND p.store.id = :storeId")
    Optional<Product> lockByIdAndStoreId(@Param("id") Long id, @Param("storeId") Long storeId);
}
