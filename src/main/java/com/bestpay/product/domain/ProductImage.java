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

@Getter
@Entity
@Table(name = "product_images")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductImage extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    /** S3 객체 키. 실제 URL은 ImageUrlResolver가 만든다. */
    @Column(name = "s3_key", nullable = false)
    private String s3Key;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    ProductImage(Product product, String s3Key, int sortOrder) {
        this.product = product;
        this.s3Key = s3Key;
        this.sortOrder = sortOrder;
    }
}
