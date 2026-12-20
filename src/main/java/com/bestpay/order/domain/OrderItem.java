package com.bestpay.order.domain;

import com.bestpay.global.common.BaseTimeEntity;
import com.bestpay.product.domain.ProductOption;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 주문 품목. 상품명·가격은 주문 당시의 값이라 상품이 바뀌어도 그대로다. */
@Getter
@Entity
@Table(name = "order_items")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderItem extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    /** 재고 차감·복구에 쓴다. */
    @Column(name = "option_id", nullable = false)
    private Long optionId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "option_name", nullable = false, length = 100)
    private String optionName;

    @Column(name = "unit_price", nullable = false)
    private int unitPrice;

    @Column(nullable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderItemStatus status;

    OrderItem(Order order, ProductOption option, int quantity) {
        this.order = order;
        this.optionId = option.getId();
        this.productName = option.getProduct().getName();
        this.optionName = option.getOptionName();
        this.unitPrice = option.price();
        this.quantity = quantity;
        this.status = OrderItemStatus.NORMAL;
    }

    public int amount() {
        return Math.multiplyExact(unitPrice, quantity);
    }
}
