package com.bestpay.product.service;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.global.response.PageResponse;
import com.bestpay.global.storage.ImageUrlResolver;
import com.bestpay.product.domain.Category;
import com.bestpay.product.domain.Inventory;
import com.bestpay.product.domain.Product;
import com.bestpay.product.domain.ProductOption;
import com.bestpay.product.domain.ProductStatus;
import com.bestpay.product.domain.StockStatus;
import com.bestpay.product.dto.AdminBarcodeLookupResponse;
import com.bestpay.product.dto.AdminProductDetailResponse;
import com.bestpay.product.dto.AdminProductRequest;
import com.bestpay.product.dto.AdminProductSummaryResponse;
import com.bestpay.product.dto.ProductSort;
import com.bestpay.product.repository.CategoryRepository;
import com.bestpay.product.repository.InventoryRepository;
import com.bestpay.product.repository.ProductOptionRepository;
import com.bestpay.product.repository.ProductRepository;
import com.bestpay.product.repository.ProductSpecs;
import com.bestpay.store.StoreProperties;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 관리자용 상품 관리. 상태(숨김·단종)와 상관없이 매장의 모든 상품을 다룬다.
 *
 * 옵션·재고 삭제는 주문·장바구니(FK)에 쓰인 적이 있으면 DB가 막으므로, 그 오류를 OPTION_IN_USE / PRODUCT_IN_USE로 바꿔 알린다.
 * 이 경우 트랜잭션 전체가 롤백된다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminProductService {

    private final ProductRepository productRepository;
    private final ProductOptionRepository productOptionRepository;
    private final CategoryRepository categoryRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryLookup inventoryLookup;
    private final StoreProperties storeProperties;
    private final ImageUrlResolver imageUrlResolver;

    // ------------------------------------------------------------------ 조회

    @Transactional(readOnly = true)
    public PageResponse<AdminProductSummaryResponse> search(
            Long categoryId, String q, ProductStatus status, ProductSort sort, int page, int size) {
        Specification<Product> spec = ProductSpecs.inStore(storeProperties.id());
        if (categoryId != null) {
            spec = spec.and(ProductSpecs.inCategories(categoryWithChildren(categoryId)));
        }
        if (status != null) {
            spec = spec.and(ProductSpecs.withStatus(status));
        }
        if (StringUtils.hasText(q)) {
            spec = spec.and(ProductSpecs.keyword(q));
        }

        Page<Product> products = productRepository.findAll(
                spec, PageRequest.of(page, size, (sort == null ? ProductSort.NEW : sort).toSort()));
        Map<Long, Inventory> inventories = inventoryLookup.byOption(
                products.getContent().stream().flatMap(p -> p.getOptions().stream()).toList());
        return PageResponse.of(products, p -> toSummary(p, inventories));
    }

    @Transactional(readOnly = true)
    public AdminProductDetailResponse get(Long productId) {
        return toDetail(find(productId));
    }

    /** 바코드 스캔: 맞는 옵션과 그 상품 전체. 없으면 PRODUCT_NOT_FOUND */
    @Transactional(readOnly = true)
    public AdminBarcodeLookupResponse findByBarcode(String barcode) {
        ProductOption option = productOptionRepository.findWithProductByBarcode(barcode.strip())
                .filter(o -> o.getProduct().getStoreId().equals(storeProperties.id()))
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
        return new AdminBarcodeLookupResponse(option.getId(), toDetail(option.getProduct()));
    }

    // ------------------------------------------------------------------ 등록·수정·삭제

    public AdminProductDetailResponse create(AdminProductRequest request) {
        Category category = findCategory(request.categoryId());
        checkBarcodes(request.options(), Set.of());

        Product product = Product.create(
                category, request.name().strip(), blankToNull(request.brand()),
                blankToNull(request.description()), request.basePrice());
        product.changeStatus(request.statusOrDefault());
        product.markFeatured(request.featuredOrDefault());
        for (AdminProductRequest.Option o : request.options()) {
            product.addOption(o.name().strip(), o.barcodeOrNull(), o.extraPrice());
        }
        if (request.imageKeys() != null) {
            product.replaceImages(request.imageKeys());
        }
        saveCheckingBarcode(product);

        // 옵션은 요청 순서대로 저장되므로 같은 위치끼리 짝지어 재고를 만든다
        for (int i = 0; i < request.options().size(); i++) {
            createInventory(product.getOptions().get(i), request.options().get(i));
        }
        return toDetail(product);
    }

    /** 전체 교체: 요청에 없는 기존 옵션은 삭제한다(주문·장바구니에 쓰인 옵션이면 OPTION_IN_USE). */
    public AdminProductDetailResponse update(Long productId, AdminProductRequest request) {
        Product product = find(productId);
        Category category = findCategory(request.categoryId());

        Map<Long, ProductOption> existing = product.getOptions().stream()
                .collect(Collectors.toMap(ProductOption::getId, Function.identity()));
        Set<Long> keptIds = new HashSet<>();
        for (AdminProductRequest.Option o : request.options()) {
            if (o.id() != null) {
                if (!existing.containsKey(o.id())) {
                    throw new BusinessException(ErrorCode.OPTION_NOT_FOUND);
                }
                if (!keptIds.add(o.id())) {
                    throw new BusinessException(ErrorCode.INVALID_INPUT, "같은 옵션 id가 두 번 들어 있습니다.");
                }
            }
        }
        // 지워지는 옵션의 바코드를 새 옵션이 이어 써도 되므로, 이 상품의 기존 옵션 바코드는 모두 사용 가능으로 본다
        checkBarcodes(request.options(), existing.keySet());

        product.update(category, request.name().strip(), blankToNull(request.brand()),
                blankToNull(request.description()), request.basePrice(),
                request.featuredOrDefault(), request.statusOrDefault());
        if (request.imageKeys() != null) {
            product.replaceImages(request.imageKeys());
        }

        removeOptions(product, existing.values().stream().filter(o -> !keptIds.contains(o.getId())).toList());

        List<AdminProductRequest.Option> newOptions = new ArrayList<>();
        for (AdminProductRequest.Option o : request.options()) {
            if (o.id() == null) {
                newOptions.add(o);
                product.addOption(o.name().strip(), o.barcodeOrNull(), o.extraPrice());
            } else {
                existing.get(o.id()).update(o.name().strip(), o.barcodeOrNull(), o.extraPrice());
            }
        }
        saveCheckingBarcode(product);

        // 새 옵션은 목록 맨 뒤에 붙으므로 뒤에서부터 짝지어 재고를 만든다
        int firstNew = product.getOptions().size() - newOptions.size();
        for (int i = 0; i < newOptions.size(); i++) {
            createInventory(product.getOptions().get(firstNew + i), newOptions.get(i));
        }
        return toDetail(product);
    }

    public AdminProductDetailResponse changeStatus(Long productId, ProductStatus status) {
        Product product = find(productId);
        product.changeStatus(status);
        return toDetail(product);
    }

    public void delete(Long productId) {
        Product product = find(productId);
        inventoryRepository.deleteAllByOptionIdIn(product.getOptions().stream().map(ProductOption::getId).toList());
        inventoryRepository.flush();
        productRepository.delete(product);
        try {
            productRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.PRODUCT_IN_USE);
        }
    }

    // ------------------------------------------------------------------ 내부

    private void removeOptions(Product product, List<ProductOption> removed) {
        if (removed.isEmpty()) {
            return;
        }
        inventoryRepository.deleteAllByOptionIdIn(removed.stream().map(ProductOption::getId).toList());
        inventoryRepository.flush();
        removed.forEach(product::removeOption);
        try {
            productRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.OPTION_IN_USE);
        }
    }

    private void createInventory(ProductOption option, AdminProductRequest.Option request) {
        inventoryRepository.save(new Inventory(
                option,
                request.quantity() == null ? 0 : request.quantity(),
                request.lowStockThreshold() == null ? Inventory.DEFAULT_LOW_STOCK_THRESHOLD : request.lowStockThreshold()));
    }

    /** 사전 검사를 통과해도 동시에 같은 바코드가 들어오면 UNIQUE 제약이 막으므로 그 오류도 같은 응답으로 바꾼다. */
    private void saveCheckingBarcode(Product product) {
        try {
            productRepository.saveAndFlush(product);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.DUPLICATE_BARCODE);
        }
    }

    /**
     * 요청 안에서 바코드가 겹치지 않는지, 이미 다른 옵션이 쓰고 있지 않는지 확인한다.
     *
     * @param ownOptionIds 이 요청에서 수정되는(바코드를 계속 쓸 수 있는) 기존 옵션 id
     */
    private void checkBarcodes(List<AdminProductRequest.Option> options, Set<Long> ownOptionIds) {
        List<String> barcodes = options.stream().map(AdminProductRequest.Option::barcodeOrNull)
                .filter(b -> b != null).toList();
        if (barcodes.size() != new HashSet<>(barcodes).size()) {
            throw new BusinessException(ErrorCode.DUPLICATE_BARCODE, "요청 안에 같은 바코드가 두 번 들어 있습니다.");
        }
        if (barcodes.isEmpty()) {
            return;
        }
        boolean takenElsewhere = productOptionRepository.findAllByBarcodeIn(barcodes).stream()
                .anyMatch(o -> !ownOptionIds.contains(o.getId()));
        if (takenElsewhere) {
            throw new BusinessException(ErrorCode.DUPLICATE_BARCODE);
        }
    }

    private Product find(Long productId) {
        return productRepository.findWithCategoryByIdAndStoreId(productId, storeProperties.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
    }

    private Category findCategory(Long categoryId) {
        return categoryRepository.findByIdAndStoreId(categoryId, storeProperties.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.CATEGORY_NOT_FOUND));
    }

    /** 카테고리 필터: 최상위면 하위 카테고리 상품까지 (숨김 여부와 상관없이) */
    private List<Long> categoryWithChildren(Long categoryId) {
        Category category = findCategory(categoryId);
        List<Long> ids = new ArrayList<>();
        ids.add(category.getId());
        categoryRepository.findAllByParentId(category.getId()).forEach(c -> ids.add(c.getId()));
        return ids;
    }

    private static String blankToNull(String s) {
        return StringUtils.hasText(s) ? s.strip() : null;
    }

    private AdminProductSummaryResponse toSummary(Product p, Map<Long, Inventory> inventories) {
        String thumbnail = p.getImages().isEmpty() ? null : imageUrlResolver.resolve(p.getImages().getFirst().getS3Key());
        return new AdminProductSummaryResponse(
                p.getId(), p.getName(), p.getBrand(), p.getCategory().getId(), p.getCategory().getName(),
                p.getBasePrice(), p.getStatus(), p.isFeatured(), p.getOptions().size(),
                StockStatus.best(p.getOptions().stream().map(o -> stockStatus(inventories.get(o.getId()))).toList()),
                thumbnail);
    }

    private AdminProductDetailResponse toDetail(Product p) {
        Map<Long, Inventory> inventories = inventoryLookup.byOption(p.getOptions());
        List<AdminProductDetailResponse.Option> options = p.getOptions().stream().map(o -> {
            Inventory inv = inventories.get(o.getId());
            return new AdminProductDetailResponse.Option(
                    o.getId(), o.getOptionName(), o.getBarcode(), o.getExtraPrice(), o.price(),
                    inv == null ? 0 : inv.getQuantity(),
                    inv == null ? Inventory.DEFAULT_LOW_STOCK_THRESHOLD : inv.getLowStockThreshold(),
                    inv != null && inv.isSoldOut(),
                    stockStatus(inv),
                    inv == null ? 0L : inv.getVersion());
        }).toList();

        return new AdminProductDetailResponse(
                p.getId(), p.getCategory().getId(), p.getCategory().getName(), p.getName(), p.getBrand(),
                p.getDescription(), p.getBasePrice(), p.getStatus(), p.isFeatured(),
                p.getImages().stream().map(i -> new AdminProductDetailResponse.Image(
                        i.getS3Key(), imageUrlResolver.resolve(i.getS3Key()))).toList(),
                options,
                StockStatus.best(options.stream().map(AdminProductDetailResponse.Option::stockStatus).toList()));
    }

    /** 재고 행이 없으면 품절로 본다. */
    private static StockStatus stockStatus(Inventory inventory) {
        return inventory == null ? StockStatus.SOLD_OUT : inventory.stockStatus();
    }
}
