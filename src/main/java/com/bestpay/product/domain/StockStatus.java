package com.bestpay.product.domain;

import java.util.Collection;

/**
 * 고객에게 보여주는 재고 상태. 정확한 수량은 노출하지 않는다.
 */
public enum StockStatus {
    AVAILABLE,
    LOW,
    SOLD_OUT;

    /** 상품 전체 상태: 옵션 중 가장 좋은 상태 (하나라도 여유 → 여유). 옵션이 없으면 품절. */
    public static StockStatus best(Collection<StockStatus> statuses) {
        if (statuses.contains(AVAILABLE)) {
            return AVAILABLE;
        }
        return statuses.contains(LOW) ? LOW : SOLD_OUT;
    }
}
