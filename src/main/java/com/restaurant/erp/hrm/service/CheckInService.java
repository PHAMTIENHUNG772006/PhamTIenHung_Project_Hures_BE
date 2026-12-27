package com.restaurant.erp.hrm.service;

import com.restaurant.erp.common.exception.BusinessException;
import com.restaurant.erp.hrm.dto.response.WorkShiftResponse;
import com.restaurant.erp.hrm.entity.WorkShift;
import com.restaurant.erp.hrm.repository.WorkShiftRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZonedDateTime;

/**
 * Service quản lý các nghiệp vụ điểm danh (Check-in/Check-out) ca làm việc của nhân viên.
 */
@Service
@RequiredArgsConstructor
public class CheckInService {

    private final WorkShiftRepository workShiftRepository;

    /**
     * Điểm danh vào ca làm việc (Check-in) cho nhân viên.
     * Cập nhật thời gian vào ca thực tế (actualCheckIn), trạng thái ca sang CHECKED_IN
     * và phương thức xác thực điểm danh (FACE_ID, QR_CODE, MANUAL).
     *
     * @param userId ID của nhân viên điểm danh
     * @param method Phương thức xác thực (mặc định FACE_ID)
     * @return WorkShiftResponse thông tin ca làm việc sau khi điểm danh vào thành công
     */
    @Transactional
    public WorkShiftResponse checkInResponse(Long userId, String method) {
        LocalDate today = LocalDate.now();
        WorkShift shift = workShiftRepository.findByUserIdAndShiftDateAndStatus(userId, today, WorkShift.ShiftStatus.SCHEDULED)
                .orElseThrow(() -> new BusinessException("Không tìm thấy ca làm việc đã xếp lịch hôm nay của nhân viên để điểm danh vào"));

        shift.setActualCheckIn(ZonedDateTime.now());
        shift.setStatus(WorkShift.ShiftStatus.CHECKED_IN);
        shift.setCheckInMethod(method != null ? method : "FACE_ID");

        return mapToResponse(workShiftRepository.save(shift));
    }

    /**
     * Điểm danh kết thúc ca làm việc (Check-out) cho nhân viên.
     * Cập nhật thời gian kết thúc ca thực tế (actualCheckOut) và chuyển trạng thái ca sang CHECKED_OUT.
     *
     * @param userId ID của nhân viên kết thúc ca
     * @return WorkShiftResponse thông tin ca làm việc sau khi kết thúc ca thành công
     */
    @Transactional
    public WorkShiftResponse checkOutResponse(Long userId) {
        LocalDate today = LocalDate.now();
        WorkShift shift = workShiftRepository.findByUserIdAndShiftDateAndStatus(userId, today, WorkShift.ShiftStatus.CHECKED_IN)
                .orElseThrow(() -> new BusinessException("Không tìm thấy ca làm việc đang hoạt động hôm nay của nhân viên để điểm danh ra"));

        shift.setActualCheckOut(ZonedDateTime.now());
        shift.setStatus(WorkShift.ShiftStatus.CHECKED_OUT);

        return mapToResponse(workShiftRepository.save(shift));
    }

    /**
     * Chuyển đổi đối tượng thực thể WorkShift sang WorkShiftResponse DTO để trả về Client.
     *
     * @param ws Thực thể WorkShift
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