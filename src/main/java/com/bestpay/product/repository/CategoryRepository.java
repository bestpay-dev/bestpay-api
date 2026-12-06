package com.bestpay.product.repository;

import com.bestpay.product.domain.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByStoreIdAndVisibleTrueOrderBySortOrderAscIdAsc(Long storeId);

    Optional<Category> findByIdAndStoreIdAndVisibleTrue(Long id, Long storeId);

    List<Category> findAllByParentIdAndVisibleTrue(Long parentId);

    // 관리자용: 숨김 카테고리도 포함

    List<Category> findAllByStoreIdOrderBySortOrderAscIdAsc(Long storeId);

    Optional<Category> findByIdAndStoreId(Long id, Long storeId);

    List<Category> findAllByParentId(Long parentId);

    boolean existsByParentId(Long parentId);

    /** 같은 위치(같은 상위 카테고리 아래, 또는 최상위끼리)에 같은 이름이 있는지. excludeId는 자기 자신을 제외할 때. */
    @Query("""
            select count(c) > 0 from Category c
            where c.storeId = :storeId and c.name = :name
              and ((:parentId is null and c.parent is null) or c.parent.id = :parentId)
              and (:excludeId is null or c.id <> :excludeId)""")
    boolean existsDuplicate(@Param("storeId") Long storeId, @Param("parentId") Long parentId,
                            @Param("name") String name, @Param("excludeId") Long excludeId);
}
