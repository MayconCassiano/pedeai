package com.hamburgueria.repository;

import com.hamburgueria.domain.Category;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findAllByOrderBySortOrderAscIdAsc();

    List<Category> findByActiveTrueOrderBySortOrderAscIdAsc();

    List<Category> findByStore_IdOrderBySortOrderAscIdAsc(Long storeId);

    List<Category> findByStore_IdAndActiveTrueOrderBySortOrderAscIdAsc(Long storeId);
}
