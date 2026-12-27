package com.restaurant.erp.inventory.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Thông tin mặt hàng trong phiếu nhập kho")
public class StockImportItemRequest {

    @Schema(description = "ID nguyên liệu (nếu có sẵn) hoặc ID tạm thời từ client (NEW-...)")
    private Object ingredientId;

    @Schema(description = "Tên nguyên vật liệu", example = "Nước ngọt Coca")
    private String name;

    @Schema(description = "Số lượng nhập kho", example = "24")
    private double quantity;

    @Schema(description = "Đơn vị tính", example = "Két")
    private String unit;

    @Schema(description = "Đơn giá nhập kho", example = "8500")
    private double cost;
}
