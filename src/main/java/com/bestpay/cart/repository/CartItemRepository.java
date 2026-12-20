package com.bestpay.cart.repository;

import com.bestpay.cart.domain.CartItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    @EntityGraph(attributePaths = {"option", "option.product", "option.product.category"})
    List<CartItem> findAllByUserIdOrderById(Long userId);

    Optional<CartItem> findByUserIdAndOptionId(Long userId, Long optionId);

    Optional<CartItem> findByIdAndUserId(Long id, Long userId);
}
