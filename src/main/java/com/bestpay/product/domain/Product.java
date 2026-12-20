package com.bestpay.product.domain;

import com.bestpay.global.common.BaseTimeEntity;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "products")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 100)
    private String brand;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** 원 단위 */
    @Column(name = "base_price", nullable = false)
    private int basePrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status;

    @Column(name = "is_featured", nullable = false)
    private boolean featured;

    @OrderBy("id")
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductOption> options = new ArrayList<>();

    @OrderBy("sortOrder, id")
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductImage> images = new ArrayList<>();

    private Product(Category category, String name, String brand, String description, int basePrice) {
        this.storeId = category.getStoreId();
        this.category = category;
        this.name = name;
        this.brand = brand;
        this.description = description;
        this.basePrice = basePrice;
        this.status = ProductStatus.ON_SALE;
    }

    public static Product create(Category category, String name, String brand, String description, int basePrice) {
        return new Product(category, name, brand, description, basePrice);
    }

    public ProductOption addOption(String optionName, String barcode, int extraPrice) {
        ProductOption option = new ProductOption(this, optionName, barcode, extraPrice);
        options.add(option);
        return option;
    }

    public void addImage(String s3Key) {
        images.add(new ProductImage(this, s3Key, images.size()));
    }

    public void update(Category category, String name, String brand, String description, int basePrice,
                       boolean featured, ProductStatus status) {
        this.category = category;
        this.name = name;
        this.brand = brand;
        this.description = description;
        this.basePrice = basePrice;
        this.featured = featured;
        this.status = status;
    }

    public Optional<ProductOption> findOption(Long optionId) {
        return options.stream().filter(o -> o.getId().equals(optionId)).findFirst();
    }

    public void removeOption(ProductOption option) {
        options.remove(option);
    }

    /** 이미지를 주어진 순서(키 목록)로 통째로 바꾼다. */
    public void replaceImages(List<String> s3Keys) {
        images.clear();
        s3Keys.forEach(this::addImage);
    }

    public boolean isOnSale() {
        return status == ProductStatus.ON_SALE;
    }

    /** 고객이 살 수 있는 상품: 판매 중이고 카테고리가 노출 중 */
    public boolean isSellable() {
        return isOnSale() && category.isDisplayed();
    }

    public void changeStatus(ProductStatus status) {
        this.status = status;
    }

    public void markFeatured(boolean featured) {
        this.featured = featured;
    }
}
