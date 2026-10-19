package com.bestpay.product.service;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.product.domain.Inventory;
import com.bestpay.product.domain.ProductOption;
import com.bestpay.product.dto.AdminInventoryRequest;
import com.bestpay.product.dto.AdminInventoryResponse;
import com.bestpay.product.repository.InventoryRepository;
import com.bestpay.product.repository.ProductOptionRepository;
import com.bestpay.store.StoreProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 재고 수정. 사장님 화면과 (나중에) 주문 처리가 같은 재고를 동시에 만질 수 있어 낙관적 락(@Version)으로 보호한다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminInventoryService {

    private final InventoryRepository inventoryRepository;
    private final ProductOptionRepository productOptionRepository;
    private final StoreProperties storeProperties;

    public AdminInventoryResponse update(Long optionId, AdminInventoryRequest request) {
        if (request.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "수량, 품절 여부, 소량 기준 중 하나 이상을 보내 주세요.");
        }
        ProductOption option = productOptionRepository.findWithProductById(optionId)
                .filter(o -> o.getProduct().getStoreId().equals(storeProperties.id()))
                .orElseThrow(() -> new BusinessException(ErrorCode.OPTION_NOT_FOUND));

        // 재고 행이 없는 옵션(예: 수동으로 넣은 데이터)은 수량 0으로 만들어 이어서 수정한다
        Inventory inventory = inventoryRepository.findById(optionId)
                .orElseGet(() -> inventoryRepository.save(new Inventory(option, 0)));

        if (request.version() != null && !request.version().equals(inventory.getVersion())) {
            throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
        }

        inventory.update(request.quantity(), request.soldOut(), request.lowStockThreshold());
        inventoryRepository.flush();   // @Version 충돌을 여기서 바로 드러낸다

        return new AdminInventoryResponse(
                optionId, inventory.getQuantity(), inventory.getLowStockThreshold(), inventory.isSoldOut(),
                inventory.stockStatus(), inventory.getVersion());
    }
}
