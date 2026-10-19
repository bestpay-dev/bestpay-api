package com.bestpay.product.repository;

import com.bestpay.product.domain.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByStoreIdAndVisibleTrueOrderBySortOrderAscIdAsc(Long storeId);

    Optional<Category> findByIdAndStoreIdAndVisibleTrue(Long id, Long storeId);

    List<Category> findAllByParentIdAndVisibleTrue(Long parentId);
}
