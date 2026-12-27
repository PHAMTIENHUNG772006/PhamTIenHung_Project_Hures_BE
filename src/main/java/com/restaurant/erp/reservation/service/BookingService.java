package com.restaurant.erp.reservation.service;

import com.restaurant.erp.branch.entity.Branch;
import com.restaurant.erp.branch.repository.BranchRepository;
import com.restaurant.erp.common.context.BranchContext;
import com.restaurant.erp.common.exception.BusinessException;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.reservation.dto.request.CreateBookingRequest;
import com.restaurant.erp.reservation.dto.request.UpdateBookingRequest;
import com.restaurant.erp.reservation.dto.response.BookingResponse;
import com.restaurant.erp.reservation.entity.Booking;
import com.restaurant.erp.reservation.repository.BookingRepository;
import com.restaurant.erp.table.entity.DiningTable;
import com.restaurant.erp.table.repository.TableRepository;
import com.restaurant.erp.user.entity.User;
import com.restaurant.erp.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý lịch đặt bàn (Reservations/Bookings) của khách hàng,
 * tích hợp khóa phân tán Redis (Distributed Locking) tránh xung đột bàn.
 */
@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final TableRepository tableRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final TableLockService tableLockService;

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
     * Lấy toàn bộ danh sách lịch đặt bàn tại chi nhánh hiện tại.
     *
     * @return List danh sách BookingResponse
     */
    public List<BookingResponse> getBookingResponses() {
        return bookingRepository.findByBranchId(getActiveBranchId()).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Tra cứu lịch sử đặt bàn của khách hàng theo số điện thoại (sắp xếp giảm dần theo thời gian).
     *
     * @param phone Số điện thoại khách hàng
     * @return List danh sách BookingResponse
     */
    public List<BookingResponse> getBookingsByPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return List.of();
        }
        return bookingRepository.findByCustomerPhoneOrderByBookingTimeDesc(phone.trim()).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Tạo yêu cầu đặt bàn mới cho khách hàng với cơ chế khóa phân tán Redis chống Overbooking.
     *
     * @param request Dữ liệu đặt bàn (tên, SĐT, giờ đến, số lượng khách, tiền cọc, ghi chú)
     * @return BookingResponse thông tin đặt bàn đã tạo
     */
    @Transactional
    public BookingResponse createBooking(CreateBookingRequest request) {
        Integer branchId = request.getBranchId() != null ? request.getBranchId() : getActiveBranchId();
        
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Chi nhánh không tồn tại"));

        DiningTable table = null;
        String bookingDateStr = request.getBookingTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        boolean tableLocked = false;

        if (request.getTableId() != null) {
            boolean locked = tableLockService.lockTable(request.getTableId(), bookingDateStr, 5, 10);
            if (!locked) {
                throw new BusinessException("Bàn ăn hiện đang có người thao tác hoặc đang bị khóa. Vui lòng thử lại sau.");
            }
            tableLocked = true;
            try {
                table = tableRepository.findById(request.getTableId())
                        .orElseThrow(() -> new ResourceNotFoundException("Bàn ăn không tồn tại"));
            } catch (Exception ex) {
                if (tableLocked) {
                    tableLockService.unlockTable(request.getTableId(), bookingDateStr);
                }
                throw ex;
            }
        }

        try {
            User customer = null;
            if (request.getCustomerId() != null) {
                customer = userRepository.findById(request.getCustomerId()).orElse(null);
            }

            Booking booking = Booking.builder()
                    .branch(branch)
                    .table(table)
                    .customer(customer)
                    .customerName(request.getCustomerName().trim())
                    .customerPhone(request.getCustomerPhone().trim())
                    .bookingTime(request.getBookingTime())
                    .partySize(request.getPartySize())
                    .depositAmount(request.getDepositAmount())
                    .status(Booking.BookingStatus.PENDING)
                    .specialRequest(request.getSpecialRequest())
                    .build();

            return mapToResponse(bookingRepository.save(booking));
        } finally {
            if (tableLocked && request.getTableId() != null) {
                tableLockService.unlockTable(request.getTableId(), bookingDateStr);
            }
        }
    }

    /**
     * Cập nhật trạng thái đặt bàn (CONFIRMED, SEATED, COMPLETED, CANCELLED).
     * Tự động đồng bộ cập nhật trạng thái bàn ăn (OCCUPIED khi SEATED, AVAILABLE khi CANCELLED).
     *
     * @param id ID của bản ghi đặt bàn
     * @param status Trạng thái mới
     * @return BookingResponse thông tin sau cập nhật
     */
    @Transactional
    public BookingResponse updateBookingStatus(Long id, Booking.BookingStatus status) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin đặt bàn với ID: " + id));
        booking.setStatus(status);
        
        if (status == Booking.BookingStatus.SEATED && booking.getTable() != null) {
            booking.getTable().setStatus(DiningTable.TableStatus.OCCUPIED);
            tableRepository.save(booking.getTable());
        } else if (status == Booking.BookingStatus.CANCELLED && booking.getTable() != null) {
            booking.getTable().setStatus(DiningTable.TableStatus.AVAILABLE);
            tableRepository.save(booking.getTable());
        }
        
        return mapToResponse(bookingRepository.save(booking));
    }

    /**
     * Chuyển đổi thực thể Booking sang BookingResponse DTO để trả về Client.
     *
     * @param booking Thực thể Booking
     * @return BookingResponse DTO
     */
    public BookingResponse mapToResponse(Booking booking) {
        if (booking == null) return null;
        return BookingResponse.builder()
                .id(booking.getId())
                .branchId(booking.getBranch().getId())
                .customerId(booking.getCustomer() != null ? booking.getCustomer().getId() : null)
                .tableId(booking.getTable() != null ? booking.getTable().getId() : null)
                .tableNumber(booking.getTable() != null ? booking.getTable().getTableNumber() : null)
                .customerName(booking.getCustomerName())
                .customerPhone(booking.getCustomerPhone())
                .bookingTime(booking.getBookingTime())
                .partySize(booking.getPartySize())
                .depositAmount(booking.getDepositAmount())
                .status(booking.getStatus())
                .specialRequest(booking.getSpecialRequest())
                .createdAt(booking.getCreatedAt())
                .build();
    }
}
