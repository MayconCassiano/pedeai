package com.hamburgueria.repository;

import com.hamburgueria.domain.StoreSettings;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface StoreSettingsRepository extends JpaRepository<StoreSettings, Long> {

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT s FROM StoreSettings s ORDER BY s.id ASC")
    List<StoreSettings> lockAllOrdered();

    default Optional<StoreSettings> lockFirst() {
        List<StoreSettings> all = lockAllOrdered();
        return all.isEmpty() ? Optional.empty() : Optional.of(all.getFirst());
    }
}
