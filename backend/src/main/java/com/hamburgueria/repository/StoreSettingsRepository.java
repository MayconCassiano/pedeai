package com.hamburgueria.repository;

import com.hamburgueria.domain.StoreSettings;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreSettingsRepository extends JpaRepository<StoreSettings, Long> {

    @Query("SELECT s FROM StoreSettings s WHERE s.store.legacy = true")
    Optional<StoreSettings> findLegacy();

    Optional<StoreSettings> findByStore_Id(Long storeId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT s FROM StoreSettings s WHERE s.store.id = :storeId")
    Optional<StoreSettings> lockByStoreId(@Param("storeId") Long storeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StoreSettings s WHERE s.store.id = :storeId")
    Optional<StoreSettings> lockByStoreIdForUpdate(@Param("storeId") Long storeId);
}
