package com.restaurant.erp.pos.service;

import com.restaurant.erp.common.exception.BusinessException;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.menu.entity.MenuItem;
import com.restaurant.erp.menu.repository.MenuItemRepository;
import com.restaurant.erp.pos.dto.request.CreateOrderItemRequest;
import com.restaurant.erp.pos.dto.response.OrderItemResponse;
import com.restaurant.erp.pos.entity.Order;
import com.restaurant.erp.pos.entity.OrderItem;
import com.restaurant.erp.pos.fsm.OrderItemStatusValidator;
import com.restaurant.erp.pos.repository.OrderItemRepository;
import com.restaurant.erp.pos.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Service quản lý chi tiết các món trong đơn hàng (Order Items),
 * kiểm soát máy trạng thái vòng đời món (FSM) và phát sự kiện realtime.
 */
@Service
@RequiredArgsConstructor
public class OrderItemService {

    private final OrderItemRepository orderItemRepository;
    private final OrderRepository orderRepository;
    private final MenuItemRepository menuItemRepository;
    private final OrderService orderService;
    private final OrderItemStatusValidator statusValidator;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Thêm món mới vào một đơn hàng đang mở (OPEN) và tính lại tổng tiền đơn hàng.
     * Phát sự kiện ApplicationEvent cho KDS và WebSocket.
     *
     * @param orderId ID đơn hàng cần thêm món
     * @param itemRequest Dữ liệu món ăn, số lượng, giá và ghi chú đặc biệt
     * @return OrderItemResponse thông tin món vừa thêm vào đơn
     */
    @Transactional
    public OrderItemResponse addItemToOrder(Long orderId, CreateOrderItemRequest itemRequest) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng không tồn tại: " + orderId));

        if (order.getStatus() != Order.OrderStatus.OPEN) {
            throw new BusinessException("Không thể thêm món vào đơn hàng đã đóng hoặc bị hủy");
        }

        MenuItem menuItem = menuItemRepository.findById(itemRequest.getMenuItemId())
                .orElseThrow(() -> new ResourceNotFoundException("Món ăn không tồn tại: " + itemRequest.getMenuItemId()));

        BigDecimal price = itemRequest.getPrice() != null ? itemRequest.getPrice() : menuItem.getPrice();
        OrderItem item = OrderItem.builder()
                .order(order)
                .menuItem(menuItem)
                .quantity(itemRequest.getQuantity())
                .price(price)
                .note(itemRequest.getNote())
                .status(OrderItem.OrderItemStatus.PENDING)
                .build();

        OrderItem saved = orderItemRepository.save(item);
        order.getItems().add(saved);
        orderService.recalculateOrderTotals(order);

        eventPublisher.publishEvent(saved);

        return mapToItemResponse(saved);
    }

    /**
     * Cập nhật trạng thái chế biến của món ăn theo quy trình FSM (PENDING -> COOKING -> READY -> SERVED -> CANCELLED).
     *
     * @param itemId ID của dòng món ăn trong order
     * @param targetStatus Trạng thái mục tiêu cần chuyển đổi
     * @return OrderItemResponse thông tin món ăn sau khi chuyển trạng thái
     */
    @Transactional
    public OrderItemResponse updateItemStatusResponse(Long itemId, OrderItem.OrderItemStatus targetStatus) {
        OrderItem item = orderItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Món trong đơn hàng không tồn tại: " + itemId));

        if (!statusValidator.isValidTransition(item.getStatus(), targetStatus)) {
            throw new BusinessException("Trạng thái chuyển đổi không hợp lệ từ " + item.getStatus() + " sang " + targetStatus);
        }

        item.setStatus(targetStatus);
        OrderItem saved = orderItemRepository.save(item);

        if (targetStatus == OrderItem.OrderItemStatus.CANCELLED) {
            orderService.recalculateOrderTotals(item.getOrder());
        }

        eventPublisher.publishEvent(saved);

        return mapToItemResponse(saved);
    }

    /**
     * Cập nhật trạng thái món ăn trong đơn (dùng cho KDS WebSocket và nội bộ).
     *
     * @param itemId ID của món ăn trong đơn
     * @param targetStatus Trạng thái mục tiêu
     * @return OrderItemResponse thông tin món ăn sau cập nhật
     */
    @Transactional
    public OrderItemResponse updateItemStatus(Long itemId, OrderItem.OrderItemStatus targetStatus) {
        return updateItemStatusResponse(itemId, targetStatus);
    }

    /**
     * Chuyển đổi thực thể OrderItem sang OrderItemResponse DTO để trả về Client.
     *
     * @param item Thực thể OrderItem
     * @return OrderItemResponse DTO
     */
    public OrderItemResponse mapToItemResponse(OrderItem item) {
        if (item == null) return null;
        BigDecimal price = item.getPrice() != null ? item.getPrice() : BigDecimal.ZERO;
        BigDecimal subtotal = price.multiply(BigDecimal.valueOf(item.getQuantity() != null ? item.getQuantity() : 1));
        return OrderItemResponse.builder()
                .id(item.getId())
                .menuItemId(item.getMenuItem() != null ? item.getMenuItem().getId() : null)
                .menuItemName(item.getMenuItem() != null ? item.getMenuItem().getName() : null)
                .quantity(item.getQuantity())
                .price(price)
                .subtotal(subtotal)
                .note(item.getNote())
                .status(item.getStatus())
                .build();
    }
}
