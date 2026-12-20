package com.bestpay.cart.service;

import com.bestpay.cart.domain.CartItem;
import com.bestpay.cart.dto.CartItemStatus;
import com.bestpay.cart.dto.CartResponse;
import com.bestpay.cart.repository.CartItemRepository;
import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.global.storage.ImageUrlResolver;
import com.bestpay.product.domain.Inventory;
import com.bestpay.product.domain.Product;
import com.bestpay.product.domain.ProductOption;
import com.bestpay.product.domain.StockStatus;
import com.bestpay.product.repository.ProductOptionRepository;
import com.bestpay.product.service.InventoryLookup;
import com.bestpay.store.StoreProperties;
import com.bestpay.user.repository.UserRepository;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 장바구니. 매장 재고는 대략적인 값이고 정확한 수량은 고객에게 알리지 않으므로,
 * 품절 여부만 확인하고 담은 수량과 재고 수량은 비교하지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final ProductOptionRepository productOptionRepository;
    private final UserRepository userRepository;
    private final InventoryLookup inventoryLookup;
    private final StoreProperties storeProperties;
    private final ImageUrlResolver imageUrlResolver;

    public CartResponse getCart(Long userId) {
        List<CartItem> items = cartItemRepository.findAllByUserIdOrderById(userId);
        Map<Long, Inventory> inventories =
                inventoryLookup.byOption(items.stream().map(CartItem::getOption).toList());

        List<CartResponse.Item> responses = items.stream()
                .map(item -> toResponse(item, status(item.getOption(), inventories.get(item.getOption().getId()))))
                .toList();
        List<CartResponse.Item> orderable = responses.stream()
                .filter(i -> i.status() == CartItemStatus.AVAILABLE)
                .toList();
        return new CartResponse(
                responses,
                orderable.stream().mapToInt(CartResponse.Item::amount).sum(),
                orderable.stream().mapToInt(CartResponse.Item::quantity).sum());
    }

    /** 이미 담긴 옵션이면 수량을 더한다. */
    @Transactional
    public CartResponse addItem(Long userId, Long optionId, int quantity) {
        // 같은 옵션을 동시에 담아도 줄이 두 개 생기지 않도록 회원 단위로 줄 세운다.
        userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        ProductOption option = productOptionRepository.findWithProductById(optionId)
                .filter(o -> o.getProduct().getStoreId().equals(storeProperties.id()) && isOnSale(o.getProduct()))
                .orElseThrow(() -> new BusinessException(ErrorCode.OPTION_NOT_FOUND));
        requireInStock(option);

        CartItem item = cartItemRepository.findByUserIdAndOptionId(userId, optionId).orElse(null);
        int total = quantity + (item == null ? 0 : item.getQuantity());
        if (total > CartItem.MAX_QUANTITY) {
            throw new BusinessException(ErrorCode.CART_QUANTITY_EXCEEDED);
        }
        if (item == null) {
            cartItemRepository.save(new CartItem(userId, option, total));
        } else {
            item.changeQuantity(total);
        }
        return getCart(userId);
    }

    /** 품절·판매 중지 상품도 수량을 줄이는 것은 된다. */
    @Transactional
    public CartResponse changeQuantity(Long userId, Long itemId, int quantity) {
        CartItem item = findOwnItem(userId, itemId);
        if (quantity > item.getQuantity()) {
            if (!isOnSale(item.getOption().getProduct())) {
                throw new BusinessException(ErrorCode.OPTION_NOT_FOUND);
            }
            requireInStock(item.getOption());
        }
        item.changeQuantity(quantity);
        return getCart(userId);
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long itemId) {
        cartItemRepository.delete(findOwnItem(userId, itemId));
        return getCart(userId);
    }

    /** 남의 장바구니 항목은 없는 것으로 응답한다. */
    private CartItem findOwnItem(Long userId, Long itemId) {
        return cartItemRepository.findByIdAndUserId(itemId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CART_ITEM_NOT_FOUND));
    }

    private void requireInStock(ProductOption option) {
        Inventory inventory = inventoryLookup.byOption(List.of(option)).get(option.getId());
        if (!isInStock(inventory)) {
            throw new BusinessException(ErrorCode.OUT_OF_STOCK);
        }
    }

    /** 재고 행이 없는 옵션은 품절로 본다. */
    private boolean isInStock(Inventory inventory) {
        return inventory != null && inventory.stockStatus() != StockStatus.SOLD_OUT;
    }

    private boolean isOnSale(Product product) {
        return product.isOnSale() && product.getCategory().isDisplayed();
    }

    private CartItemStatus status(ProductOption option, Inventory inventory) {
        if (!isOnSale(option.getProduct())) {
            return CartItemStatus.NOT_ON_SALE;
        }
        return isInStock(inventory) ? CartItemStatus.AVAILABLE : CartItemStatus.SOLD_OUT;
    }

    private CartResponse.Item toResponse(CartItem item, CartItemStatus status) {
        ProductOption option = item.getOption();
        Product product = option.getProduct();
        String imageUrl = product.getImages().isEmpty()
                ? null : imageUrlResolver.resolve(product.getImages().getFirst().getS3Key());
        return new CartResponse.Item(
                item.getId(),
                product.getId(),
                product.getName(),
                option.getId(),
                option.getOptionName(),
                imageUrl,
                option.price(),
                item.getQuantity(),
                option.price() * item.getQuantity(),
                status);
    }
}
