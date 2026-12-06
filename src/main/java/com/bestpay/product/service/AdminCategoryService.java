package com.bestpay.product.service;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.product.domain.Category;
import com.bestpay.product.dto.AdminCategoryCreateRequest;
import com.bestpay.product.dto.AdminCategoryResponse;
import com.bestpay.product.dto.AdminCategoryUpdateRequest;
import com.bestpay.product.repository.CategoryRepository;
import com.bestpay.product.repository.ProductRepository;
import com.bestpay.store.StoreProperties;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자용 카테고리 관리 (2단계). 지우는 대신 숨기는 것을 권장하며, 삭제는 비어 있는 카테고리만 된다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminCategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final StoreProperties storeProperties;

    @Transactional(readOnly = true)
    public List<AdminCategoryResponse> getTree() {
        List<Category> all = categoryRepository.findAllByStoreIdOrderBySortOrderAscIdAsc(storeProperties.id());

        Map<Long, List<AdminCategoryResponse>> childrenByParent = new LinkedHashMap<>();
        for (Category c : all) {
            if (c.getParent() != null) {
                childrenByParent.computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>()).add(toResponse(c, List.of()));
            }
        }
        return all.stream()
                .filter(c -> c.getParent() == null)
                .map(c -> toResponse(c, childrenByParent.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    public AdminCategoryResponse create(AdminCategoryCreateRequest request) {
        Long storeId = storeProperties.id();
        String name = request.name().strip();

        Category category;
        if (request.parentId() == null) {
            category = Category.root(storeId, name, request.sortOrderOrDefault());
        } else {
            Category parent = find(request.parentId());
            if (parent.getParent() != null) {
                throw new BusinessException(ErrorCode.INVALID_CATEGORY_PARENT);
            }
            category = Category.child(parent, name, request.sortOrderOrDefault());
        }
        if (categoryRepository.existsDuplicate(storeId, request.parentId(), name, null)) {
            throw new BusinessException(ErrorCode.DUPLICATE_CATEGORY);
        }
        return toResponse(categoryRepository.save(category), List.of());
    }

    public AdminCategoryResponse update(Long categoryId, AdminCategoryUpdateRequest request) {
        Category category = find(categoryId);
        String name = request.name().strip();
        Long parentId = category.getParent() == null ? null : category.getParent().getId();
        if (categoryRepository.existsDuplicate(storeProperties.id(), parentId, name, categoryId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_CATEGORY);
        }
        category.update(name, request.sortOrder(), request.visible());
        return toResponse(category, List.of());
    }

    public void delete(Long categoryId) {
        Category category = find(categoryId);
        if (categoryRepository.existsByParentId(categoryId) || productRepository.existsByCategoryId(categoryId)) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_EMPTY);
        }
        categoryRepository.delete(category);
    }

    private Category find(Long categoryId) {
        return categoryRepository.findByIdAndStoreId(categoryId, storeProperties.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.CATEGORY_NOT_FOUND));
    }

    private AdminCategoryResponse toResponse(Category c, List<AdminCategoryResponse> children) {
        return new AdminCategoryResponse(
                c.getId(), c.getParent() == null ? null : c.getParent().getId(),
                c.getName(), c.getSortOrder(), c.isVisible(), children);
    }
}
