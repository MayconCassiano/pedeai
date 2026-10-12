package com.hamburgueria.repository;

import com.hamburgueria.domain.Discount;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DiscountRepository extends JpaRepository<Discount, Long> {

    @Query("SELECT DISTINCT d FROM Discount d LEFT JOIN FETCH d.categories WHERE d.store.id = :storeId ORDER BY d.id ASC")
    List<Discount> findAllWithCategoriesByStoreId(@Param("storeId") Long storeId);

    @Query("SELECT DISTINCT d FROM Discount d LEFT JOIN FETCH d.categories WHERE d.id = :id")
    Optional<Discount> findByIdWithCategories(@Param("id") Long id);

    @Query("SELECT DISTINCT d FROM Discount d LEFT JOIN FETCH d.categories WHERE d.active = true AND d.store.id = :storeId")
    List<Discount> findActiveWithCategoriesByStoreId(@Param("storeId") Long storeId);
}
