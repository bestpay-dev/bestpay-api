package com.bestpay.product.repository;

import com.bestpay.product.domain.Inventory;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    List<Inventory> findAllByOptionIdIn(Collection<Long> optionIds);

    void deleteAllByOptionIdIn(Collection<Long> optionIds);
}
