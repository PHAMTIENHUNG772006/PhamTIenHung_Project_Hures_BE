package com.restaurant.erp.kds.service;

import com.restaurant.erp.common.context.BranchContext;
import com.restaurant.erp.pos.dto.OrderDto;
import com.restaurant.erp.pos.entity.Order;
import com.restaurant.erp.pos.entity.OrderItem;
import com.restaurant.erp.pos.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý màn hình hiển thị bếp KDS (Kitchen Display System),
 * trích xuất các phiếu chế biến (Kitchen Tickets) đang chờ nấu, đang nấu hoặc đã sẵn sàng.
 */
@Service
@RequiredArgsConstructor
public class KdsService {

    private final OrderRepository orderRepository;

    /**
     * Lấy ID chi nhánh hiện tại từ Context.
     *
     * @return Integer ID chi nhánh hoạt động
     */
    private Integer getActiveBranchId() {
        Integer branchId = BranchContext.getCurrentBranchId();
        if (branchId == null) {
            return 1;
        }
        return branchId;
    }

    /**
     * Lấy toàn bộ phiếu gọi món bếp đang hoạt động tại chi nhánh hiện tại.
     *
     * @return List danh sách OrderDto đại diện cho các vé chế biến bếp
     */
    public List<OrderDto> getActiveKitchenTickets() {
        return getActiveKitchenTickets(getActiveBranchId());
    }

    /**
     * Lấy toàn bộ phiếu gọi món bếp đang hoạt động theo ID chi nhánh chỉ định.
     * Chỉ lấy các đơn có trạng thái OPEN hoặc BILL_REQUESTED và các món PENDING, COOKING, READY.
     *
     * @param branchId ID chi nhánh cần xem màn bếp
     * @return List danh sách OrderDto chứa các món bếp cần chế biến
     */
    public List<OrderDto> getActiveKitchenTickets(Integer branchId) {
        Integer targetBranchId = branchId != null ? branchId : getActiveBranchId();
        return orderRepository.findByBranchId(targetBranchId).stream()
                .filter(order -> order.getStatus() == Order.OrderStatus.OPEN 
                        || order.getStatus() == Order.OrderStatus.BILL_REQUESTED)
                .map(this::mapToKdsTicket)
                .filter(ticket -> !ticket.getItems().isEmpty())
                .collect(Collectors.toList());
    }

    /**
     * Lọc và chuyển đổi Order sang OrderDto chỉ chứa các món đang ở trạng thái cần chế biến trong bếp.
     *
     * @param order Thực thể đơn hàng Order
     * @return OrderDto phiếu bếp
     */
    private OrderDto mapToKdsTicket(Order order) {
        List<OrderItem> activeItems = order.getItems().stream()
                .filter(item -> item.getStatus() == OrderItem.OrderItemStatus.PENDING 
                        || item.getStatus() == OrderItem.OrderItemStatus.COOKING
                        || item.getStatus() == OrderItem.OrderItemStatus.READY)
                .collect(Collectors.toList());

        return OrderDto.builder()
                .id(order.getId())
                .branchId(order.getBranch().getId())
                .tableId(order.getTableId())
                .waiterId(order.getWaiter() != null ? order.getWaiter().getId() : null)
                .status(order.getStatus())
                .items(activeItems.stream().map(this::mapItemToDto).collect(Collectors.toList()))
                .build();
    }

    /**
     * Chuyển đổi thực thể OrderItem sang OrderDto.OrderItemDto cho vé KDS.
     *
     * @param item Thực thể OrderItem
     * @return OrderDto.OrderItemDto
     */
    private OrderDto.OrderItemDto mapItemToDto(OrderItem item) {
        return OrderDto.OrderItemDto.builder()
                .id(item.getId())
                .menuItemId(item.getMenuItem().getId())
                .menuItemName(item.getMenuItem().getName())
                .quantity(item.getQuantity())
                .note(item.getNote())
                .status(item.getStatus())
                .build();
    }
}
