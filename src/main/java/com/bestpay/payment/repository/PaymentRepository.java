package com.bestpay.payment.repository;

import com.bestpay.payment.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    boolean existsByOrderIdAndPaymentKey(Long orderId, String paymentKey);
}
