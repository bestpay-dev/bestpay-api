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
 * 2단계 카테고리 (예: 필기구 > 볼펜). parent가 null이면 최상위.
 */
@Getter
@Entity
@Table(name = "categories")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Category parent;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_visible", nullable = false)
    private boolean visible;

    private Category(Long storeId, Category parent, String name, int sortOrder) {
        this.storeId = storeId;
        this.parent = parent;
        this.name = name;
        this.sortOrder = sortOrder;
        this.visible = true;
    }

    public static Category root(Long storeId, String name, int sortOrder) {
        return new Category(storeId, null, name, sortOrder);
    }

    public static Category child(Category parent, String name, int sortOrder) {
        return new Category(parent.getStoreId(), parent, name, sortOrder);
    }

    /** 고객에게 보이는지: 자신과 상위 카테고리가 모두 보여야 한다. */
    public boolean isDisplayed() {
        return visible && (parent == null || parent.isVisible());
    }

    public void hide() {
        this.visible = false;
    }

    public void update(String name, int sortOrder, boolean visible) {
        this.name = name;
        this.sortOrder = sortOrder;
        this.visible = visible;
    }
}
