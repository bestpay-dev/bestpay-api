package com.bestpay.product.service;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.global.response.PageResponse;
import com.bestpay.global.storage.ImageUrlResolver;
import com.bestpay.product.domain.Category;
import com.bestpay.product.domain.Inventory;
import com.bestpay.product.domain.Product;
import com.bestpay.product.domain.ProductOption;
import com.bestpay.product.domain.StockStatus;
import com.bestpay.product.dto.CategoryResponse;
import com.bestpay.product.dto.ProductDetailResponse;
import com.bestpay.product.dto.ProductSearchCondition;
import com.bestpay.product.dto.ProductSummaryResponse;
import com.bestpay.product.repository.CategoryRepository;
import com.bestpay.product.repository.InventoryRepository;
import com.bestpay.product.repository.ProductRepository;
import com.bestpay.product.repository.ProductSpecs;
import com.bestpay.store.StoreProperties;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 고객용 카테고리·상품 조회.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductQueryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final StoreProperties storeProperties;
    private final ImageUrlResolver imageUrlResolver;

    /** 보이는 카테고리만 트리로. 숨김 처리된 상위 카테고리의 하위는 함께 빠진다. */
    public List<CategoryResponse> getCategoryTree() {
        List<Category> categories =
                categoryRepository.findAllByStoreIdAndVisibleTrueOrderBySortOrderAscIdAsc(storeProperties.id());

        Map<Long, List<CategoryResponse>> childrenByParent = new LinkedHashMap<>();
        for (Category c : categories) {
            if (c.getParent() != null) {
                childrenByParent.computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>())
                        .add(new CategoryResponse(c.getId(), c.getName(), List.of()));
            }
        }
        return categories.stream()
                .filter(c -> c.getParent() == null)
                .map(c -> new CategoryResponse(c.getId(), c.getName(), childrenByParent.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    public PageResponse<ProductSummaryResponse> searchProducts(ProductSearchCondition condition, int page, int size) {
        Specification<Product> spec = ProductSpecs.onSaleInStore(storeProperties.id());
        if (condition.categoryId() != null) {
            spec = spec.and(ProductSpecs.inCategories(categoryWithChildren(condition.categoryId())));
        }
        if (Boolean.TRUE.equals(condition.featured())) {
            spec = spec.and(ProductSpecs.featured());
        }
        if (condition.hasKeyword()) {
            spec = spec.and(ProductSpecs.keyword(condition.q()));
        }

        Page<Product> products = productRepository.findAll(
                spec, PageRequest.of(page, size, condition.sortOrDefault().toSort()));

        Map<Long, StockStatus> stock = stockStatusByOption(
                products.getContent().stream().flatMap(p -> p.getOptions().stream()).toList());
        return PageResponse.of(products, p -> toSummary(p, stock));
    }

    public ProductDetailResponse getProduct(Long productId) {
        Product product = productRepository.findWithCategoryByIdAndStoreId(productId, storeProperties.id())
                .filter(p -> p.isOnSale() && p.getCategory().isDisplayed())
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));

        Map<Long, StockStatus> stock = stockStatusByOption(product.getOptions());
        List<ProductDetailResponse.Option> options = product.getOptions().stream()
                .map(o -> new ProductDetailResponse.Option(o.getId(), o.getOptionName(), o.price(), stock.get(o.getId())))
                .toList();

        return new ProductDetailResponse(
                product.getId(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getName(),
                product.getBrand(),
                product.getDescription(),
                product.getBasePrice(),
                product.getImages().stream().map(i -> imageUrlResolver.resolve(i.getS3Key())).toList(),
                options,
                StockStatus.best(options.stream().map(ProductDetailResponse.Option::stockStatus).toList()));
    }

    private List<Long> categoryWithChildren(Long categoryId) {
        Category category = categoryRepository.findByIdAndStoreIdAndVisibleTrue(categoryId, storeProperties.id())
                .filter(Category::isDisplayed)
                .orElseThrow(() -> new BusinessException(ErrorCode.CATEGORY_NOT_FOUND));
        List<Long> ids = new ArrayList<>();
        ids.add(category.getId());
        categoryRepository.findAllByParentIdAndVisibleTrue(category.getId()).forEach(c -> ids.add(c.getId()));
        return ids;
    }

    /** 옵션별 재고 상태. 재고 행이 없는 옵션은 품절로 본다. */
    private Map<Long, StockStatus> stockStatusByOption(Collection<ProductOption> options) {
        if (options.isEmpty()) {
            return Map.of();
        }
        Map<Long, Inventory> inventories = inventoryRepository
                .findAllByOptionIdIn(options.stream().map(ProductOption::getId).toList())
                .stream()
                .collect(Collectors.toMap(Inventory::getOptionId, Function.identity()));
        return options.stream().collect(Collectors.toMap(
                ProductOption::getId,
                o -> inventories.containsKey(o.getId()) ? inventories.get(o.getId()).stockStatus() : StockStatus.SOLD_OUT));
    }

    private ProductSummaryResponse toSummary(Product p, Map<Long, StockStatus> stock) {
        int minPrice = p.getOptions().stream().mapToInt(ProductOption::price).min().orElse(p.getBasePrice());
        String thumbnail = p.getImages().isEmpty() ? null : imageUrlResolver.resolve(p.getImages().getFirst().getS3Key());
        StockStatus status = StockStatus.best(p.getOptions().stream().map(o -> stock.get(o.getId())).toList());
        return new ProductSummaryResponse(p.getId(), p.getName(), p.getBrand(), minPrice, thumbnail, status, p.isFeatured());
    }
}
