package com.hamburgueria.repository;

import com.hamburgueria.domain.StoreInvite;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreInviteRepository extends JpaRepository<StoreInvite, Long> {

    List<StoreInvite> findByStore_IdOrderByCreatedAtDesc(Long storeId);

    Optional<StoreInvite> findByIdAndStore_Id(Long id, Long storeId);

    Optional<StoreInvite> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM StoreInvite i WHERE i.tokenHash = :tokenHash")
    Optional<StoreInvite> lockByTokenHash(@Param("tokenHash") String tokenHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            """
            UPDATE StoreInvite i
            SET i.revokedAt = :now
            WHERE i.store.id = :storeId
              AND i.email = :email
              AND i.usedAt IS NULL
              AND i.revokedAt IS NULL
            """)
    int revokeActiveByStoreAndEmail(
            @Param("storeId") Long storeId, @Param("email") String email, @Param("now") java.time.Instant now);
}