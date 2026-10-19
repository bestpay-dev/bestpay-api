package com.bestpay.product.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 보낸 항목만 바꾼다 (하나 이상 필요).
 *
 * @param quantity          실제 수량
 * @param soldOut           true면 수량과 상관없이 품절 표시
 * @param lowStockThreshold 이 수량 이하이면 고객에게 "소량"으로 보인다
 * @param version           화면에서 읽은 재고 version. 보내면 그 사이 바뀐 경우 409(CONCURRENT_MODIFICATION)로 막는다
 */
public record AdminInventoryRequest(
        @Min(0) @Max(99_999) Integer quantity,
        Boolean soldOut,
        @Min(0) @Max(9_999) Integer lowStockThreshold,
        Long version) {

    public boolean isEmpty() {
        return quantity == null && soldOut == null && lowStockThreshold == null;
    }
}
