package com.hamburgueria.repository;

import com.hamburgueria.domain.StoreMembership;
import com.hamburgueria.domain.StoreMembershipId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreMembershipRepository extends JpaRepository<StoreMembership, StoreMembershipId> {

    boolean existsByUserId(Long userId);

    boolean existsByStoreIdAndUserId(Long storeId, Long userId);

    long countByUserId(Long userId);

    long countByStoreId(Long storeId);

    List<StoreMembership> findByStoreIdOrderByCreatedAtAsc(Long storeId);

    Optional<StoreMembership> findByStoreIdAndUserId(Long storeId, Long userId);

    @Query("SELECT m.storeId FROM StoreMembership m WHERE m.userId = :userId")
    List<Long> findStoreIdsByUserId(@Param("userId") Long userId);

    @Query("SELECT m.storeId, COUNT(m) FROM StoreMembership m GROUP BY m.storeId")
    List<Object[]> countGroupedByStoreId();
}
