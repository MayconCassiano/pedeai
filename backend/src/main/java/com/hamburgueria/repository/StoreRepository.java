package com.hamburgueria.repository;

import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreRepository extends JpaRepository<Store, Long> {

    Optional<Store> findByLegacyTrue();

    Optional<Store> findBySlug(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    long countByStatus(StoreStatus status);

    long countByLegacyTrue();

    @Query(
            """
            SELECT s FROM Store s
            WHERE (:q IS NULL OR :q = ''
                OR LOWER(s.tradeName) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(s.slug) LIKE LOWER(CONCAT('%', :q, '%')))
              AND (:status IS NULL OR s.status = :status)
            """)
    Page<Store> search(@Param("q") String q, @Param("status") StoreStatus status, Pageable pageable);
}
