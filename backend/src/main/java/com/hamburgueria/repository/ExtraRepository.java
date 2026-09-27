package com.hamburgueria.repository;

import com.hamburgueria.domain.Extra;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExtraRepository extends JpaRepository<Extra, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Extra e WHERE e.id = :id")
    Optional<Extra> lockById(@Param("id") Long id);
}
