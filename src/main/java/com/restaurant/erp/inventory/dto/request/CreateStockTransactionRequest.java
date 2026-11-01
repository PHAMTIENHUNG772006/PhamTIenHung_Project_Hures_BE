package com.restaurant.erp.inventory.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Yêu cầu nhập kho nguyên vật liệu (Đơn lẻ hoặc theo Phiếu lô hàng)")
public class CreateStockTransactionRequest {

    // --- CÁC TRƯỜNG CHO GIAO DỊCH ĐƠN LẺ ---
    @Schema(description = "ID nguyên vật liệu chi nhánh", example = "1")
    private Integer ingredientId;

    @Schema(description = "Loại giao dịch (IMPORT, EXPORT, ADJUSTMENT, RETURN)", example = "IMPORT")
    @Builder.Default
    private String transactionType = "IMPORT";

    @Schema(description = "Số lượng nhập kho", example = "20")
    @Positive(message = "Số lượng phải lớn hơn 0")
    private Double quantity;

    @Schema(description = "Đơn giá nhập kho (VNĐ)", example = "150000")
    @PositiveOrZero(message = "Đơn giá không được âm")
    @Builder.Default
    private double unitPrice = 0.0;

    @Schema(description = "Ghi chú giao dịch")
    private String note;

    // --- CÁC TRƯỜNG CHO PHIẾU NHẬP THEO LÔ (BATCH INVOICE) ---
    @Schema(description = "Nhà cung cấp thực phẩm", example = "Nhà máy Coca cola")
    private String supplier;

    @Schema(description = "Ngày giờ lập phiếu nhập kho", example = "2026-10-21T14:41:00Z")
    private String importDate;

    @Schema(description = "ID chi nhánh (nếu có)")
    private Integer branchId;

    @Schema(description = "Danh sách chi tiết các mặt hàng trong hóa đơn nhập kho")
    @Valid
    private List<StockImportItemRequest> items;
}

