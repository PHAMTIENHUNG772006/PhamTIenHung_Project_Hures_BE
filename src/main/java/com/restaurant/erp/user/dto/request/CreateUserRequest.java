package com.restaurant.erp.user.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.restaurant.erp.user.entity.User.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Admin request to create a managed user account")
public class CreateUserRequest {

    @Schema(description = "Assigned branch ID", example = "1")
    private Integer branchId;

    @Schema(description = "Full name", example = "Nguyễn Văn A", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Họ và tên không được để trống")
    @Size(min = 2, max = 100, message = "Họ và tên phải từ 2 đến 100 ký tự")
    private String fullName;

    @Schema(description = "Unique login username", example = "manager_hn", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Tên đăng nhập không được để trống")
    @Size(min = 3, max = 100, message = "Tên đăng nhập phải từ 3 đến 100 ký tự")
    @Pattern(regexp = "^[a-zA-Z0-9._@-]+$", message = "Tên đăng nhập chỉ được chứa chữ cái, số và ký tự . _ @ -")
    private String username;

    @Schema(description = "Initial password", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = 6, max = 100, message = "Mật khẩu phải từ 6 đến 100 ký tự")
    private String password;

    @Schema(description = "Contact phone number", example = "0912345678")
    @Pattern(regexp = "^$|^(0|\\+84)[0-9]{9,10}$", message = "Số điện thoại phải từ 10-11 chữ số hợp lệ")
    private String phoneNumber;

    @Schema(description = "Managed system role", example = "MANAGER", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "Vai trò người dùng không được để trống")
    private UserRole role;

    @Schema(description = "Optional POS/KDS quick PIN (4-6 digits)", example = "1234")
    @Pattern(regexp = "^$|^[0-9]{4,6}$", message = "Mã PIN phải từ 4 đến 6 chữ số")
    private String pinCode;

    @Schema(description = "Initial active status", example = "true")
    @Builder.Default
    private Boolean isActive = true;
}
