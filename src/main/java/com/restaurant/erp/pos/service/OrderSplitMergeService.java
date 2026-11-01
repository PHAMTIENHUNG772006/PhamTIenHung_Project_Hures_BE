package com.restaurant.erp.pos.service;

import com.restaurant.erp.common.exception.BusinessException;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.pos.entity.Order;
import com.restaurant.erp.pos.entity.OrderItem;
import com.restaurant.erp.pos.repository.OrderItemRepository;
import com.restaurant.erp.pos.repository.OrderRepository;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Service quản lý nghiệp vụ tách đơn (Split Order) và gộp đơn (Merge Order) giữa các bàn ăn.
 */
@Service
@RequiredArgsConstructor
public class OrderSplitMergeService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderService orderService;

    /**
     * Tách một số món ăn từ đơn hàng gốc sang một bàn mới / đơn hàng mới.
     * Tự động tính toán lại tổng tiền cho cả đơn gốc và đơn mới.
     *
     * @param originalOrderId ID của đơn hàng gốc
     * @param orderItemIds Danh sách ID các món cần tách sang bàn mới
     * @param newTableId ID của bàn ăn mới nhận các món tách
     * @return Order thực thể đơn hàng mới vừa tạo
     */
    @Transactional
    public Order splitOrder(long originalOrderId, List<Long> orderItemIds, long newTableId) {
        Order originalOrder = orderRepository.findById(originalOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng không tồn tại"));

        Order newOrder = Order.builder()
                .branch(originalOrder.getBranch())
                .tableId(newTableId)
                .waiter(originalOrder.getWaiter())
                .status(Order.OrderStatus.OPEN)
                .build();
        newOrder = orderRepository.save(newOrder);

        List<OrderItem> itemsToMove = orderItemRepository.findAllById(orderItemIds);
        for (OrderItem item : itemsToMove) {
            if (item.getOrder().getId() != originalOrderId) {
                throw new BusinessException("Món ăn không thuộc về đơn hàng gốc");
            }
            item.setOrder(newOrder);
        }
        orderItemRepository.saveAll(itemsToMove);

        // Tính lại tổng tiền cho cả 2 đơn
        orderService.recalculateOrderTotals(originalOrder);
        orderService.recalculateOrderTotals(newOrder);

        return newOrder;
    }

    /**
     * Gộp toàn bộ các món từ đơn hàng nguồn vào đơn hàng đích và xóa đơn hàng nguồn.
     * Tự động cập nhật lại tổng tiền hóa đơn cho đơn hàng đích.
     *
     * @param sourceOrderId ID của đơn hàng nguồn cần gộp
     * @param destinationOrderId ID của đơn hàng đích tiếp nhận toàn bộ món
     */
    @Transactional
    public void mergeOrders(long sourceOrderId, long destinationOrderId) {
        Order sourceOrder = orderRepository.findById(sourceOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng nguồn"));
        Order destinationOrder = orderRepository.findById(destinationOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng đích"));

        List<OrderItem> sourceOrderItems = sourceOrder.getItems();
        for (OrderItem item : sourceOrderItems) {
            item.setOrder(destinationOrder);
        }
        orderItemRepository.saveAll(sourceOrderItems);
        
        // Tính lại tổng tiền cho đơn hàng đích
        orderService.recalculateOrderTotals(destinationOrder);
        
        orderRepository.delete(sourceOrder);
    }
}