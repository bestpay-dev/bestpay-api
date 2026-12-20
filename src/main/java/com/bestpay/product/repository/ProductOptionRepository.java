package com.bestpay.product.repository;

import com.bestpay.product.domain.ProductOption;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductOptionRepository extends JpaRepository<ProductOption, Long> {

    List<ProductOption> findAllByBarcodeIn(Collection<String> barcodes);

    @EntityGraph(attributePaths = {"product", "product.category"})
    Optional<ProductOption> findWithProductByBarcode(String barcode);

    @EntityGraph(attributePaths = "product")
    Optional<ProductOption> findWithProductById(Long id);

    @EntityGraph(attributePaths = {"product", "product.category"})
    List<ProductOption> findAllWithProductByIdIn(Collection<Long> ids);
}
