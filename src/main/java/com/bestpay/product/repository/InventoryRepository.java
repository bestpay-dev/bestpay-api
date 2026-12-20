package com.bestpay.product.repository;

import com.bestpay.product.domain.Inventory;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    List<Inventory> findAllByOptionIdIn(Collection<Long> optionIds);

    void deleteAllByOptionIdIn(Collection<Long> optionIds);

    /**
     * 품절 처리되지 않았고 수량이 충분할 때만 뺀다. 반환값이 0이면 빼지 않은 것.
     * version도 올려, 같은 때 저장하는 관리자 화면이 덮어쓰지 못하게 한다.
     */
    @Modifying(flushAutomatically = true)
    @Query("update Inventory i set i.quantity = i.quantity - :quantity, i.version = i.version + 1, "
            + "i.updatedAt = :now where i.optionId = :optionId and i.soldOut = false and i.quantity >= :quantity")
    int decrease(@Param("optionId") Long optionId, @Param("quantity") int quantity, @Param("now") LocalDateTime now);
}
