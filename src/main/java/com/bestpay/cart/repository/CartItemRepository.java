package com.bestpay.cart.repository;

import com.bestpay.cart.domain.CartItem;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    @EntityGraph(attributePaths = {"option", "option.product", "option.product.category"})
    List<CartItem> findAllByUserIdOrderById(Long userId);

    Optional<CartItem> findByUserIdAndOptionId(Long userId, Long optionId);

    Optional<CartItem> findByIdAndUserId(Long id, Long userId);

    @Modifying(flushAutomatically = true)
    @Query("delete from CartItem c where c.userId = :userId and c.option.id in :optionIds")
    void deleteByUserIdAndOptionIdIn(@Param("userId") Long userId, @Param("optionIds") Collection<Long> optionIds);
}
