package com.bestpay.product.service;

import com.bestpay.product.domain.Inventory;
import com.bestpay.product.domain.ProductOption;
import com.bestpay.product.repository.InventoryRepository;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 옵션들의 재고를 한 번의 쿼리로 가져온다. 재고 행이 없는 옵션은 결과에 없다. */
@Component
@RequiredArgsConstructor
public class InventoryLookup {

    private final InventoryRepository inventoryRepository;

    public Map<Long, Inventory> byOption(Collection<ProductOption> options) {
        if (options.isEmpty()) {
            return Map.of();
        }
        return inventoryRepository.findAllByOptionIdIn(options.stream().map(ProductOption::getId).toList()).stream()
                .collect(Collectors.toMap(Inventory::getOptionId, Function.identity()));
    }
}
