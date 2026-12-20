package com.bestpay.payment.service;

import com.bestpay.cart.repository.CartItemRepository;
import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.order.domain.Order;
import com.bestpay.order.domain.OrderItem;
import com.bestpay.order.domain.OrderStatus;
import com.bestpay.order.dto.OrderResponse;
import com.bestpay.order.repository.OrderRepository;
import com.bestpay.payment.domain.Payment;
import com.bestpay.payment.dto.PaymentConfirmRequest;
import com.bestpay.payment.repository.PaymentRepository;
import com.bestpay.payment.toss.TossPayment;
import com.bestpay.payment.toss.TossPaymentsClient;
import com.bestpay.product.repository.InventoryRepository;
import com.bestpay.store.StoreProperties;
import com.bestpay.store.repository.StoreSettingsRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 결제 승인. 주문 행을 잠그고 재고를 뺀 뒤 마지막에 토스에 승인을 요청한다.
 * 승인 전에 걸러지는 실패는 돈이 빠지지 않고, 승인에 실패하면 트랜잭션째 되돌아간다.
 */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final InventoryRepository inventoryRepository;
    private final CartItemRepository cartItemRepository;
    private final StoreSettingsRepository storeSettingsRepository;
    private final StoreProperties storeProperties;
    private final TossPaymentsClient tossPaymentsClient;
    private final Clock clock;

    @Transactional
    public OrderResponse confirm(Long userId, PaymentConfirmRequest request) {
        // 같은 주문의 요청을 줄 세운다. 이 잠금이 트랜잭션의 첫 조회여야 앞 요청의 결과가 보인다.
        Order order = orderRepository.findForUpdate(request.orderId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        if (order.getStatus() == OrderStatus.PAID
                && paymentRepository.existsByOrderIdAndPaymentKey(order.getId(), request.paymentKey())) {
            return OrderResponse.from(order);
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException(ErrorCode.INVALID_ORDER_STATUS);
        }
        if (order.getTotalAmount() != request.amount()) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        requireStillAcceptable(order, now);
        takeStock(order, now);

        TossPayment approved = tossPaymentsClient.confirm(
                request.paymentKey(), order.getOrderNo(), order.getTotalAmount());

        order.changeStatus(OrderStatus.PAID, userId, null, now);
        paymentRepository.save(new Payment(
                order.getId(),
                approved.paymentKey(),
                approved.method(),
                approved.totalAmount(),
                approved.approvedAt() == null
                        ? now : approved.approvedAt().atZoneSameInstant(clock.getZone()).toLocalDateTime(),
                approved.raw()));
        cartItemRepository.deleteByUserIdAndOptionIdIn(
                userId, order.getItems().stream().map(OrderItem::getOptionId).toList());
        return OrderResponse.from(order);
    }

    private void requireStillAcceptable(Order order, LocalDateTime now) {
        boolean paused = storeSettingsRepository.findById(storeProperties.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND))
                .isOrderingPaused();
        if (paused) {
            throw new BusinessException(ErrorCode.ORDERING_PAUSED);
        }
        if (!LocalDateTime.of(order.getPickupSlot().getDate(), order.getPickupSlot().getStartTime()).isAfter(now)) {
            throw new BusinessException(ErrorCode.PICKUP_SLOT_UNAVAILABLE);
        }
    }

    /** 교착을 피하려고 옵션 id 순서로 뺀다. */
    private void takeStock(Order order, LocalDateTime now) {
        order.getItems().stream().sorted(Comparator.comparing(OrderItem::getOptionId)).forEach(item -> {
            if (inventoryRepository.decrease(item.getOptionId(), item.getQuantity(), now) == 0) {
                throw new BusinessException(ErrorCode.OUT_OF_STOCK,
                        "'%s (%s)' 상품의 재고가 부족합니다.".formatted(item.getProductName(), item.getOptionName()));
            }
        });
    }
}
