package com.restaurant.erp.pos.service;

import com.restaurant.erp.branch.entity.Branch;
import com.restaurant.erp.branch.repository.BranchRepository;
import com.restaurant.erp.common.context.BranchContext;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.menu.entity.MenuItem;
import com.restaurant.erp.menu.repository.MenuItemRepository;
import com.restaurant.erp.pos.dto.request.CreateOrderItemRequest;
import com.restaurant.erp.pos.dto.request.CreateOrderRequest;
import com.restaurant.erp.pos.dto.response.OrderItemResponse;
import com.restaurant.erp.pos.dto.response.OrderResponse;
import com.restaurant.erp.pos.entity.Order;
import com.restaurant.erp.pos.entity.OrderItem;
import com.restaurant.erp.pos.repository.OrderRepository;
import com.restaurant.erp.table.entity.DiningTable;
import com.restaurant.erp.table.repository.TableRepository;
import com.restaurant.erp.user.entity.User;
import com.restaurant.erp.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý đơn hàng tại bàn (POS Orders), tính toán thuế VAT, giảm giá và tổng tiền hóa đơn.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final TableRepository tableRepository;
    private final MenuItemRepository menuItemRepository;

    /**
     * Lấy ID chi nhánh hiện tại từ Context.
     *
     * @return Integer ID chi nhánh hoạt động
     */
    private Integer getActiveBranchId() {
        Integer branchId = BranchContext.getCurrentBranchId();
        if (branchId == null) {
            return branchRepository.findAll().stream().findFirst().map(Branch::getId).orElse(1);
        }
        return branchId;
    }

    /**
     * Lấy danh sách toàn bộ đơn hàng của chi nhánh hiện tại kèm danh sách món chi tiết.
     *
     * @return List danh sách OrderResponse
     */
    public List<OrderResponse> getOrderResponses() {
        return orderRepository.findByBranchId(getActiveBranchId()).stream()
                .map(this::mapToOrderResponse)
                .collect(Collectors.toList());
    }

    /**
     * Lấy thông tin chi tiết của một đơn hàng cụ thể theo ID.
     *
     * @param id ID của đơn hàng
     * @return OrderResponse chi tiết đơn hàng
     */
    public OrderResponse getOrderResponseById(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng không tồn tại: " + id));
        return mapToOrderResponse(order);
    }

    /**
     * Khởi tạo một đơn hàng mới tại bàn cho khách, ghi nhận nhân viên phục vụ, các món gọi ban đầu và tự động tính tiền.
     *
     * @param request Dữ liệu tạo đơn (bàn, nhân viên phục vụ, thu ngân, món ăn kèm số lượng)
     * @return OrderResponse thông tin đơn hàng vừa khởi tạo
     */
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        Integer branchId = request.getBranchId() != null ? request.getBranchId() : getActiveBranchId();
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Chi nhánh không tồn tại: " + branchId));

        User waiter = null;
        if (request.getWaiterId() != null) {
            waiter = userRepository.findById(request.getWaiterId()).orElse(null);
        }

        User cashier = null;
        if (request.getCashierId() != null) {
            cashier = userRepository.findById(request.getCashierId()).orElse(null);
        }

        Order order = Order.builder()
                .branch(branch)
                .tableId(request.getTableId())
                .waiter(waiter)
                .cashier(cashier)
                .bookingId(request.getBookingId())
                .status(Order.OrderStatus.OPEN)
                .totalAmount(BigDecimal.ZERO)
                .discountAmount(request.getDiscountAmount() != null ? request.getDiscountAmount() : BigDecimal.ZERO)
                .taxAmount(request.getTaxAmount() != null ? request.getTaxAmount() : BigDecimal.ZERO)
                .finalAmount(BigDecimal.ZERO)
                .items(new ArrayList<>())
                .build();

        Order saved = orderRepository.save(order);

        if (request.getItems() != null && !request.getItems().isEmpty()) {
            for (CreateOrderItemRequest itemReq : request.getItems()) {
                MenuItem menuItem = menuItemRepository.findById(itemReq.getMenuItemId())
                        .orElseThrow(() -> new ResourceNotFoundException("Món ăn không tồn tại: " + itemReq.getMenuItemId()));
                BigDecimal price = itemReq.getPrice() != null ? itemReq.getPrice() : menuItem.getPrice();
                OrderItem item = OrderItem.builder()
                        .order(saved)
                        .menuItem(menuItem)
                        .quantity(itemReq.getQuantity())
                        .price(price)
                        .note(itemReq.getNote())
                        .status(OrderItem.OrderItemStatus.PENDING)
                        .build();
                saved.getItems().add(item);
            }
            recalculateOrderTotals(saved);
        }

        return mapToOrderResponse(saved);
    }

    /**
     * Tính toán lại tổng tiền món ăn, thuế VAT 8% và số tiền thanh toán cuối cùng của đơn hàng.
     * Bỏ qua các món đã bị hủy (CANCELLED).
     *
     * @param order Thực thể đơn hàng cần cập nhật tổng tiền
     */
    @Transactional
    public void recalculateOrderTotals(Order order) {
        BigDecimal total = BigDecimal.ZERO;
        for (OrderItem item : order.getItems()) {
            if (item.getStatus() != OrderItem.OrderItemStatus.CANCELLED) {
                total = total.add(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            }
        }
        order.setTotalAmount(total);

        // Tính 8% thuế GTGT VAT
        BigDecimal tax = total.subtract(order.getDiscountAmount()).multiply(BigDecimal.valueOf(0.08));
        if (tax.compareTo(BigDecimal.ZERO) < 0) {
            tax = BigDecimal.ZERO;
        }
        order.setTaxAmount(tax);

        BigDecimal finalAmt = total.subtract(order.getDiscountAmount()).add(tax);
        if (finalAmt.compareTo(BigDecimal.ZERO) < 0) {
            finalAmt = BigDecimal.ZERO;
        }
        order.setFinalAmount(finalAmt);

        orderRepository.save(order);
    }

    /**
     * Chuyển đổi thực thể Order sang OrderResponse DTO để trả về Client.
     *
     * @param order Thực thể Order
     * @return OrderResponse DTO
     */
    public OrderResponse mapToOrderResponse(Order order) {
        if (order == null) return null;
        String tableName = null;
        if (order.getTableId() != null) {
            tableName = tableRepository.findById(order.getTableId().intValue())
                    .map(DiningTable::getTableNumber)
                    .orElse("Bàn #" + order.getTableId());
        }

        List<OrderItemResponse> itemResponses = order.getItems() != null
                ? order.getItems().stream().map(this::mapToOrderItemResponse).collect(Collectors.toList())
                : new ArrayList<>();

        return OrderResponse.builder()
                .id(order.getId())
                .branchId(order.getBranch() != null ? order.getBranch().getId() : null)
                .tableId(order.getTableId())
                .tableName(tableName)
                .waiterId(order.getWaiter() != null ? order.getWaiter().getId() : null)
                .waiterName(order.getWaiter() != null ? order.getWaiter().getFullName() : null)
                .cashierId(order.getCashier() != null ? order.getCashier().getId() : null)
                .bookingId(order.getBookingId())
                .totalAmount(order.getTotalAmount())
                .discountAmount(order.getDiscountAmount())
                .taxAmount(order.getTaxAmount())
                .finalAmount(order.getFinalAmount())
                .status(order.getStatus())
                .items(itemResponses)
                .createdAt(order.getCreatedAt())
                .build();
    }

    /**
     * Chuyển đổi thực thể OrderItem sang OrderItemResponse DTO.
     *
     * @param item Thực thể OrderItem
     * @return OrderItemResponse DTO
     */
    public OrderItemResponse mapToOrderItemResponse(OrderItem item) {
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
