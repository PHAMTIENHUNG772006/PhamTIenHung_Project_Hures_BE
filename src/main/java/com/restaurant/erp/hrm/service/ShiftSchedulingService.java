package com.restaurant.erp.hrm.service;

import com.restaurant.erp.branch.entity.Branch;
import com.restaurant.erp.branch.repository.BranchRepository;
import com.restaurant.erp.common.context.BranchContext;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.hrm.dto.request.ScheduleShiftRequest;
import com.restaurant.erp.hrm.dto.response.WorkShiftResponse;
import com.restaurant.erp.hrm.entity.WorkShift;
import com.restaurant.erp.hrm.repository.WorkShiftRepository;
import com.restaurant.erp.user.entity.User;
import com.restaurant.erp.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý lịch phân ca làm việc (Roster Scheduling) của nhân sự theo từng chi nhánh.
 */
@Service
@RequiredArgsConstructor
public class ShiftSchedulingService {

    private final WorkShiftRepository workShiftRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    /**
     * Lấy ID chi nhánh hiện tại từ ThreadLocal Context của request.
     *
     * @return Integer ID chi nhánh hoạt động
     */
    private Integer getActiveBranchId() {
        Integer branchId = BranchContext.getCurrentBranchId();
        if (branchId == null) {
            throw new RuntimeException("Ngữ cảnh chi nhánh chưa được thiết lập");
        }
        return branchId;
    }

    /**
     * Lấy danh sách lịch ca làm việc theo ngày chỉ định (hoặc toàn bộ ca nếu không truyền ngày) tại chi nhánh hiện tại.
     *
     * @param date Ngày làm việc cần tra cứu (nullable)
     * @return List danh sách WorkShiftResponse
     */
    public List<WorkShiftResponse> getShiftResponsesForDate(LocalDate date) {
        Integer branchId = getActiveBranchId();
        List<WorkShift> shifts = (date != null)
                ? workShiftRepository.findByBranchIdAndShiftDate(branchId, date)
                : workShiftRepository.findByBranchId(branchId);
        return shifts.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    /**
     * Tạo mới hoặc xếp lịch ca làm việc cho một nhân sự theo yêu cầu.
     *
     * @param request Dữ liệu yêu cầu phân ca gồm userId, branchId, ngày làm, giờ bắt đầu và kết thúc ca
     * @return WorkShiftResponse thông tin ca làm việc đã được xếp lịch
     */
    @Transactional
    public WorkShiftResponse scheduleShift(ScheduleShiftRequest request) {
        Integer branchId = request.getBranchId() != null ? request.getBranchId() : getActiveBranchId();
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + branchId));
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với ID: " + request.getUserId()));

        WorkShift shift = WorkShift.builder()
                .branch(branch)
                .user(user)
                .shiftDate(request.getShiftDate())
                .scheduledStart(request.getScheduledStart())
                .scheduledEnd(request.getScheduledEnd())
                .status(WorkShift.ShiftStatus.SCHEDULED)
                .createdAt(ZonedDateTime.now())
                .build();

        return mapToResponse(workShiftRepository.save(shift));
    }

    /**
     * Chuyển đổi thực thể WorkShift sang WorkShiftResponse DTO để trả về Client.
     *
     * @param ws Thực thể ca làm việc WorkShift
     * @return WorkShiftResponse DTO
     */
    public WorkShiftResponse mapToResponse(WorkShift ws) {
        if (ws == null) return null;
        return WorkShiftResponse.builder()
                .id(ws.getId())
                .branchId(ws.getBranch().getId())
                .userId(ws.getUser().getId())
                .userFullName(ws.getUser().getFullName())
                .shiftDate(ws.getShiftDate())
                .scheduledStart(ws.getScheduledStart())
                .scheduledEnd(ws.getScheduledEnd())
                .actualCheckIn(ws.getActualCheckIn())
                .actualCheckOut(ws.getActualCheckOut())
                .status(ws.getStatus())
                .checkInMethod(ws.getCheckInMethod())
                .build();
    }
}