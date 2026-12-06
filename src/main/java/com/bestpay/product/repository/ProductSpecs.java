package com.bestpay.product.repository;

import com.bestpay.product.domain.Category;
import com.bestpay.product.domain.Product;
import com.bestpay.product.domain.ProductStatus;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import java.util.Collection;
import org.springframework.data.jpa.domain.Specification;

/**
 * 고객용 상품 목록 조회 조건.
 */
public final class ProductSpecs {

    /** ngram_token_size(기본 2)보다 짧은 검색어는 FULLTEXT로 찾을 수 없어 LIKE로 검색한다. */
    static final int FULLTEXT_MIN_LENGTH = 2;

    private ProductSpecs() {
    }

    /** 판매 중이고, 카테고리와 그 상위 카테고리가 모두 숨김 처리되지 않은 상품 */
    public static Specification<Product> onSaleInStore(Long storeId) {
        return (root, query, cb) -> {
            Join<Product, Category> category = root.join("category");
            Join<Category, Category> parent = category.join("parent", JoinType.LEFT);
            return cb.and(
                    cb.equal(root.get("storeId"), storeId),
                    cb.equal(root.get("status"), ProductStatus.ON_SALE),
                    cb.isTrue(category.get("visible")),
                    cb.or(cb.isNull(parent.get("id")), cb.isTrue(parent.get("visible"))));
        };
    }

    /** 관리자용: 상태·카테고리 숨김과 상관없이 매장의 모든 상품 */
    public static Specification<Product> inStore(Long storeId) {
        return (root, query, cb) -> cb.equal(root.get("storeId"), storeId);
    }

    public static Specification<Product> withStatus(ProductStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Product> inCategories(Collection<Long> categoryIds) {
        return (root, query, cb) -> root.get("category").get("id").in(categoryIds);
    }

    public static Specification<Product> featured() {
        return (root, query, cb) -> cb.isTrue(root.get("featured"));
    }

    /**
     * 상품명·브랜드 검색.
     * 2글자 이상: MySQL FULLTEXT(ngram) 구문 검색 — "모나미 볼펜" 처럼 붙어 있는 순서 그대로 찾는다.
     * 1글자: LIKE 부분 일치.
     */
    public static Specification<Product> keyword(String keyword) {
        String q = keyword.strip();
        if (q.codePointCount(0, q.length()) < FULLTEXT_MIN_LENGTH) {
            String pattern = "%" + escapeLike(q) + "%";
            return (root, query, cb) -> cb.or(
                    cb.like(root.get("name"), pattern, '\\'),
                    cb.like(root.get("brand"), pattern, '\\'));
        }
        String phrase = "\"" + q.replace("\"", " ") + "\"";
        return (root, query, cb) -> cb.greaterThan(
                cb.function("match_against", Double.class, root.get("name"), root.get("brand"), cb.literal(phrase)),
                0.0);
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
