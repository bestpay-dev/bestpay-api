package com.bestpay.product.domain;

import com.bestpay.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/**
 * 실제 판매 단위(SKU). 옵션이 없는 상품도 "기본" 옵션 하나를 가진다.
 * 재고는 Inventory(option_id 공유)에 있다.
 */
@Getter
@Entity
@Table(name = "product_options")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductOption extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "option_name", nullable = false, length = 100)
    private String optionName;

    @Column(length = 50, unique = true)
    private String barcode;

    @Column(name = "extra_price", nullable = false)
    private int extraPrice;

    ProductOption(Product product, String optionName, String barcode, int extraPrice) {
        this.product = product;
        this.optionName = optionName;
        this.barcode = barcode;
        this.extraPrice = extraPrice;
    }

    public void update(String optionName, String barcode, int extraPrice) {
        this.optionName = optionName;
        this.barcode = barcode;
        this.extraPrice = extraPrice;
    }

    /** 기본가 + 옵션 추가금 */
    public int price() {
        return product.getBasePrice() + extraPrice;
    }
}
