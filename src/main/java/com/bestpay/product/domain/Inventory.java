package com.bestpay.product.domain;

import com.bestpay.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 옵션(SKU)별 재고. 오프라인 판매가 계속 일어나므로 "대략적인" 값이며,
 * 최종 확인은 사장님의 주문 수락 단계에서 한다.
 */
@Getter
@Entity
@Table(name = "inventories")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inventory extends BaseTimeEntity {

    public static final int DEFAULT_LOW_STOCK_THRESHOLD = 3;

    @Id
    @Column(name = "option_id")
    private Long optionId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "option_id")
    private ProductOption option;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "low_stock_threshold", nullable = false)
    private int lowStockThreshold;

    /** 수량과 별개로 사장님이 직접 품절 처리 */
    @Column(name = "is_sold_out", nullable = false)
    private boolean soldOut;

    @Version
    @Column(nullable = false)
    private Long version;

    public Inventory(ProductOption option, int quantity) {
        this(option, quantity, DEFAULT_LOW_STOCK_THRESHOLD);
    }

    public Inventory(ProductOption option, int quantity, int lowStockThreshold) {
        this.option = option;
        this.quantity = quantity;
        this.lowStockThreshold = lowStockThreshold;
    }

    /** 값이 null인 항목은 바꾸지 않는다. */
    public void update(Integer quantity, Boolean soldOut, Integer lowStockThreshold) {
        if (quantity != null) {
            this.quantity = quantity;
        }
        if (soldOut != null) {
            this.soldOut = soldOut;
        }
        if (lowStockThreshold != null) {
            this.lowStockThreshold = lowStockThreshold;
        }
    }

    public StockStatus stockStatus() {
        if (soldOut || quantity <= 0) {
            return StockStatus.SOLD_OUT;
        }
        return quantity <= lowStockThreshold ? StockStatus.LOW : StockStatus.AVAILABLE;
    }

    public void markSoldOut(boolean soldOut) {
        this.soldOut = soldOut;
    }
}
