package com.restaurant.erp.user.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Admin request to toggle user active status")
public class UpdateUserStatusRequest {

    @Schema(description = "Target active flag", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "Trạng thái kích hoạt không được để trống")
    private Boolean isActive;
}
