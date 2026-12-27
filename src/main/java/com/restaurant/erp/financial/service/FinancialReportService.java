package com.restaurant.erp.financial.service;

import com.restaurant.erp.common.context.BranchContext;
import com.restaurant.erp.common.exception.BusinessException;
import com.restaurant.erp.financial.dto.response.FinancialReportResponse;
import com.restaurant.erp.financial.entity.DailyFinancialSummary;
import com.restaurant.erp.financial.repository.DailyFinancialSummaryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service tổng hợp và trích xuất báo cáo tài chính hàng ngày (Daily Financial Summary),
 * doanh thu thuần, chi phí nguyên liệu (Food Cost/BOM) của từng chi nhánh.
 */
@Service
@RequiredArgsConstructor
public class FinancialReportService {

    private final DailyFinancialSummaryRepository dailyFinancialSummaryRepository;

    /**
     * Lấy ID chi nhánh hiện tại từ ThreadLocal Context.
     *
     * @return Integer ID chi nhánh
     */
    private Integer getActiveBranchId() {
        Integer branchId = BranchContext.getCurrentBranchId();
        if (branchId == null) {
            throw new BusinessException("Ngữ cảnh chi nhánh chưa được thiết lập");
        }
        return branchId;
    }

    /**
     * Lấy danh sách báo cáo tổng hợp tài chính theo từng ngày của chi nhánh hiện tại.
     * Bao gồm: Tổng số đơn hàng, doanh thu gộp, tổng chi phí món ăn và tỷ lệ phần trăm food cost.
     *
     * @return List danh sách FinancialReportResponse
     */
    public List<FinancialReportResponse> getDailyFinancialSummaryResponses() {
        return dailyFinancialSummaryRepository.findByBranchId(getActiveBranchId()).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Chuyển đổi thực thể DailyFinancialSummary sang FinancialReportResponse DTO để trả về Client.
     *
     * @param sum Thực thể DailyFinancialSummary
     * @return FinancialReportResponse DTO
     */
    public FinancialReportResponse mapToResponse(DailyFinancialSummary sum) {
        if (sum == null) return null;
        return FinancialReportResponse.builder()
                .branchId(sum.getBranchId())
                .reportDate(sum.getReportDate())
                .totalOrders(sum.getTotalOrders())
                .grossRevenue(sum.getGrossRevenue())
                .totalFoodCost(sum.getTotalFoodCost())
                .foodCostPercentage(sum.getFoodCostPercentage())
                .build();
    }
}