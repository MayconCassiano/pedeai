package com.hamburgueria.repository;

import com.hamburgueria.domain.ProductExtra;
import com.hamburgueria.domain.ProductExtraId;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductExtraRepository extends JpaRepository<ProductExtra, ProductExtraId> {
    @Query("SELECT pe FROM ProductExtra pe JOIN FETCH pe.extra WHERE pe.product.id = :productId")
    List<ProductExtra> findByProductId(@Param("productId") Long productId);

    @Query("SELECT pe FROM ProductExtra pe JOIN FETCH pe.extra WHERE pe.id.productId IN :productIds")
    List<ProductExtra> findByProductIdIn(@Param("productIds") Collection<Long> productIds);

    boolean existsByProductId(Long productId);

    void deleteByProductId(Long productId);
}
