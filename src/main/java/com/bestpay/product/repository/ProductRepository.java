package com.bestpay.product.repository;

import com.bestpay.product.domain.Product;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    @EntityGraph(attributePaths = "category")
    Optional<Product> findWithCategoryByIdAndStoreId(Long id, Long storeId);

    boolean existsByCategoryId(Long categoryId);
}
