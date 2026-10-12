package com.hamburgueria.repository;

import com.hamburgueria.domain.Extra;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExtraRepository extends JpaRepository<Extra, Long> {

    List<Extra> findByCategory_Id(Long categoryId);

    @Query("SELECT e FROM Extra e JOIN FETCH e.category")
    List<Extra> findAllWithCategory();

    @Query("SELECT e FROM Extra e JOIN FETCH e.category WHERE e.store.id = :storeId")
    List<Extra> findAllWithCategoryByStoreId(@Param("storeId") Long storeId);

    List<Extra> findByStore_Id(Long storeId);

    Optional<Extra> findByIdAndStore_Id(Long id, Long storeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Extra e WHERE e.id = :id")
    Optional<Extra> lockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Extra e WHERE e.id = :id AND e.store.id = :storeId")
    Optional<Extra> lockByIdAndStoreId(@Param("id") Long id, @Param("storeId") Long storeId);
}
