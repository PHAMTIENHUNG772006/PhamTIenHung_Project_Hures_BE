package com.restaurant.erp.pos.service;

import com.restaurant.erp.common.exception.BusinessException;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.pos.dto.request.ProcessPaymentRequest;
import com.restaurant.erp.pos.dto.response.PaymentResponse;
import com.restaurant.erp.pos.entity.Order;
import com.restaurant.erp.pos.entity.Payment;
import com.restaurant.erp.pos.repository.OrderRepository;
import com.restaurant.erp.pos.repository.PaymentRepository;
import com.restaurant.erp.table.entity.DiningTable;
import com.restaurant.erp.table.repository.TableRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;

/**
 * Service xử lý thanh toán hóa đơn (Payments) và cập nhật trạng thái bàn ăn sau khi thanh toán.
 */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final TableRepository tableRepository;

    /**
     * Xử lý thanh toán đơn hàng (Tiền mặt, Thẻ tín dụng, Chuyển khoản QR...),
     * chuyển trạng thái đơn sang PAID và cập nhật bàn ăn sang trạng thái cần dọn dẹp (NEEDS_CLEANING).
     *
     * @param request Dữ liệu thanh toán gồm orderId, số tiền (amount), phương thức (method) và mã đối soát
     * @return PaymentResponse thông tin hóa đơn thanh toán
     */
    @Transactional
    public PaymentResponse processPayment(ProcessPaymentRequest request) {
        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng không tồn tại: " + request.getOrderId()));

        if (order.getStatus() == Order.OrderStatus.PAID) {
            throw new BusinessException("Đơn hàng này đã được thanh toán trước đó");
        }

        Payment payment = Payment.builder()
                .order(order)
                .amount(request.getAmount())
                .method(request.getMethod())
                .transactionReference(request.getTransactionReference())
                .paidAt(ZonedDateTime.now())
                .build();

        Payment saved = paymentRepository.save(payment);

        order.setStatus(Order.OrderStatus.PAID);
        orderRepository.save(order);

        if (order.getTableId() != null) {
            tableRepository.findById(order.getTableId().intValue()).ifPresent(table -> {
                table.setStatus(DiningTable.TableStatus.NEEDS_CLEANING);
                tableRepository.save(table);
            });
        }

        return mapToPaymentResponse(saved);
    }

    /**
     * Chuyển đổi thực thể Payment sang PaymentResponse DTO để trả về Client.
     *
     * @param payment Thực thể Payment
     * @return PaymentResponse DTO
     */
    public PaymentResponse mapToPaymentResponse(Payment payment) {
        if (payment == null) return null;
        return PaymentResponse.builder()
                .id(payment.getId())
                .orderId(payment.getOrder() != null ? payment.getOrder().getId() : null)
                .amount(payment.getAmount())
                .method(payment.getMethod())
                .transactionReference(payment.getTransactionReference())
                .paidAt(payment.getPaidAt())
                .build();
    }
}
