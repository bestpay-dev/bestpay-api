package com.bestpay.order.service;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.global.response.PageResponse;
import com.bestpay.order.domain.Order;
import com.bestpay.order.dto.OrderCreateRequest;
import com.bestpay.order.dto.OrderResponse;
import com.bestpay.order.dto.OrderSummaryResponse;
import com.bestpay.order.repository.OrderRepository;
import com.bestpay.pickup.repository.PickupSlotRepository;
import com.bestpay.pickup.service.PickupSlotService;
import com.bestpay.product.domain.Inventory;
import com.bestpay.product.domain.ProductOption;
import com.bestpay.product.domain.StockStatus;
import com.bestpay.product.repository.ProductOptionRepository;
import com.bestpay.product.service.InventoryLookup;
import com.bestpay.store.StoreProperties;
import com.bestpay.store.repository.StoreSettingsRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 고객 주문. 주문을 만들 때 픽업 자리를 잡고, 재고는 결제가 승인될 때 뺀다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OrderRepository orderRepository;
    private final ProductOptionRepository productOptionRepository;
    private final InventoryLookup inventoryLookup;
    private final PickupSlotService pickupSlotService;
    private final PickupSlotRepository pickupSlotRepository;
    private final StoreSettingsRepository storeSettingsRepository;
    private final StoreProperties storeProperties;
    private final Clock clock;

    @Transactional
    public OrderResponse create(Long userId, OrderCreateRequest request) {
        requireOrderingOpen();
        Map<Long, ProductOption> options = findOrderableOptions(request.items());
        requirePayableTotal(request.items(), options);
        // 자리를 잡은 뒤 실패하면 트랜잭션과 함께 되돌아간다.
        pickupSlotService.reserve(request.pickupSlotId());

        LocalDateTime now = LocalDateTime.now(clock);
        Order order = Order.create(
                nextOrderNo(now.toLocalDate()),
                storeProperties.id(),
                userId,
                pickupSlotRepository.getReferenceById(request.pickupSlotId()),
                "%04d".formatted(RANDOM.nextInt(10_000)),
                request.requestMemo() == null || request.requestMemo().isBlank() ? null : request.requestMemo().strip(),
                now);
        request.items().forEach(i -> order.addItem(options.get(i.optionId()), i.quantity()));
        return OrderResponse.from(orderRepository.save(order));
    }

    public PageResponse<OrderSummaryResponse> getMyOrders(Long userId, int page, int size) {
        Sort newestFirst = Sort.by(Sort.Direction.DESC, "createdAt", "id");
        return PageResponse.of(
                orderRepository.findByUserId(userId, PageRequest.of(page, size, newestFirst)),
                OrderSummaryResponse::from);
    }

    /** 남의 주문은 없는 것으로 응답한다. */
    public OrderResponse getMyOrder(Long userId, String orderNo) {
        return orderRepository.findByOrderNoAndUserId(orderNo, userId)
                .map(OrderResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }

    private void requireOrderingOpen() {
        boolean paused = storeSettingsRepository.findById(storeProperties.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND))
                .isOrderingPaused();
        if (paused) {
            throw new BusinessException(ErrorCode.ORDERING_PAUSED);
        }
    }

    /** 요청한 옵션이 모두 판매 중이고 품절이 아닌지 확인한다. 수량은 재고와 비교하지 않는다(장바구니와 같은 기준). */
    private Map<Long, ProductOption> findOrderableOptions(List<OrderCreateRequest.Item> items) {
        List<Long> ids = items.stream().map(OrderCreateRequest.Item::optionId).toList();
        if (ids.stream().distinct().count() != ids.size()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "같은 옵션은 한 번만 보내 주세요.");
        }
        Map<Long, ProductOption> options = productOptionRepository.findAllWithProductByIdIn(ids).stream()
                .filter(o -> o.getProduct().getStoreId().equals(storeProperties.id()) && o.getProduct().isSellable())
                .collect(Collectors.toMap(ProductOption::getId, Function.identity()));
        if (options.size() != ids.size()) {
            throw new BusinessException(ErrorCode.OPTION_NOT_FOUND);
        }

        Map<Long, Inventory> inventories = inventoryLookup.byOption(options.values());
        for (Long id : ids) {
            Inventory inventory = inventories.get(id);
            // 재고 행이 없는 옵션은 품절로 본다.
            if (inventory == null || inventory.stockStatus() == StockStatus.SOLD_OUT) {
                ProductOption option = options.get(id);
                throw new BusinessException(ErrorCode.OUT_OF_STOCK,
                        "'%s (%s)' 상품이 품절되었습니다.".formatted(option.getProduct().getName(), option.getOptionName()));
            }
        }
        return options;
    }

    /** 0원은 결제할 수 없고, 합계는 INT 컬럼에 들어가야 한다. */
    private void requirePayableTotal(List<OrderCreateRequest.Item> items, Map<Long, ProductOption> options) {
        long total = items.stream()
                .mapToLong(i -> (long) options.get(i.optionId()).price() * i.quantity())
                .sum();
        if (total <= 0 || total > Integer.MAX_VALUE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "결제할 수 없는 주문 금액입니다.");
        }
    }

    /** 예: BP20261017-0001 */
    private String nextOrderNo(LocalDate date) {
        orderRepository.increaseSequence(storeProperties.id(), date);
        int sequence = orderRepository.findSequence(storeProperties.id(), date);
        return "BP%s-%04d".formatted(date.format(DateTimeFormatter.BASIC_ISO_DATE), sequence);
    }
}
