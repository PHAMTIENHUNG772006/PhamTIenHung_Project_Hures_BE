package com.restaurant.erp.user.controller;

import com.restaurant.erp.common.response.ApiResponse;
import com.restaurant.erp.user.dto.request.CreateUserRequest;
import com.restaurant.erp.user.dto.request.LoginRequest;
import com.restaurant.erp.user.dto.request.RefreshTokenRequest;
import com.restaurant.erp.user.dto.request.RegisterRequest;
import com.restaurant.erp.user.dto.request.ResetPasswordRequest;
import com.restaurant.erp.user.dto.request.UpdateUserRequest;
import com.restaurant.erp.user.dto.request.UpdateUserStatusRequest;
import com.restaurant.erp.user.dto.response.AuthResponse;
import com.restaurant.erp.user.dto.response.UserResponse;
import com.restaurant.erp.user.entity.User;
import com.restaurant.erp.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "User & Authentication", description = "APIs for user auth and management")
public class UserController {

    private final UserService userService;

    @PostMapping({"/api/auth/login", "/api/users/login"})
    @Operation(summary = "Đăng nhập tài khoản và thiết lập HttpOnly Cookie")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        AuthResponse authResponse = userService.loginUser(request);

        boolean isHttps = httpRequest.isSecure() || "https".equalsIgnoreCase(httpRequest.getHeader("X-Forwarded-Proto"));
        org.springframework.http.ResponseCookie cookie = org.springframework.http.ResponseCookie.from("token", authResponse.getToken())
                .httpOnly(true)
                .secure(isHttps)
                .path("/")
                .maxAge(java.time.Duration.ofDays(1))
                .sameSite("Strict")
                .build();

        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success(authResponse, "Đăng nhập thành công"));
    }

    @PostMapping({"/api/auth/logout", "/api/users/logout"})
    @Operation(summary = "Đăng xuất tài khoản và xóa HttpOnly Cookie")
    public ResponseEntity<ApiResponse<Void>> logout(jakarta.servlet.http.HttpServletRequest httpRequest) {
        boolean isHttps = httpRequest.isSecure() || "https".equalsIgnoreCase(httpRequest.getHeader("X-Forwarded-Proto"));
        org.springframework.http.ResponseCookie clearCookie = org.springframework.http.ResponseCookie.from("token", "")
                .httpOnly(true)
                .secure(isHttps)
                .path("/")
                .maxAge(0)
                .sameSite("Strict")
                .build();

        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.SET_COOKIE, clearCookie.toString())
                .body(ApiResponse.success(null, "Đăng xuất thành công"));
    }

    @GetMapping({"/api/auth/me", "/api/users/me"})
    @Operation(summary = "Lấy thông tin người dùng hiện tại từ Context xác thực")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser() {
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Người dùng chưa được xác thực"));
        }
        return ResponseEntity.ok(ApiResponse.success(userService.getUserResponseByUsername(auth.getName())));
    }

    @PostMapping({"/api/auth/refresh", "/api/users/refresh"})
    @Operation(summary = "Làm mới Access Token")
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        AuthResponse authResponse = userService.refreshTokenUser(request);

        boolean isHttps = httpRequest.isSecure() || "https".equalsIgnoreCase(httpRequest.getHeader("X-Forwarded-Proto"));
        org.springframework.http.ResponseCookie cookie = org.springframework.http.ResponseCookie.from("token", authResponse.getToken())
                .httpOnly(true)
                .secure(isHttps)
                .path("/")
                .maxAge(java.time.Duration.ofDays(1))
                .sameSite("Strict")
                .build();

        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success(authResponse, "Cấp mới token thành công"));
    }

    @PostMapping({"/api/auth/register", "/api/users/register"})
    @Operation(summary = "Đăng ký tài khoản người dùng")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(ApiResponse.success(userService.registerUser(request), "Đăng ký người dùng thành công"));
    }

    @GetMapping("/api/users")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Lấy danh sách người dùng có lọc theo vai trò, chi nhánh, trạng thái và từ khóa")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAllUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) User.UserRole role,
            @RequestParam(required = false) Integer branchId,
            @RequestParam(required = false) Boolean isActive) {
        return ResponseEntity.ok(ApiResponse.success(
                userService.getAllUserResponses(keyword, role, branchId, isActive)
        ));
    }

    @GetMapping("/api/users/roles")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Lấy danh sách các vai trò nội bộ được quản lý")
    public ResponseEntity<ApiResponse<List<User.UserRole>>> getManagedRoles() {
        return ResponseEntity.ok(ApiResponse.success(userService.getManagedRoles()));
    }

    @PostMapping("/api/users")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin tạo tài khoản người dùng mới theo vai trò quản lý")
    public ResponseEntity<ApiResponse<UserResponse>> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                userService.createManagedUser(request),
                "Tạo tài khoản người dùng thành công"
        ));
    }

    @GetMapping("/api/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Lấy chi tiết người dùng theo ID")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(userService.getUserResponseById(id)));
    }

    @PutMapping("/api/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Cập nhật thông tin người dùng")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                userService.updateUser(id, request, getAuthenticatedUsername()),
                "Cập nhật thông tin người dùng thành công"
        ));
    }

    @PatchMapping("/api/users/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Khóa hoặc mở khóa tài khoản người dùng")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request) {
        UserResponse updated = userService.updateUserStatus(id, request.getIsActive(), getAuthenticatedUsername());
        String message = Boolean.TRUE.equals(request.getIsActive())
                ? "Đã mở khóa tài khoản thành công"
                : "Đã khóa tài khoản thành công";
        return ResponseEntity.ok(ApiResponse.success(updated, message));
    }

    @PatchMapping("/api/users/{id}/reset-password")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin đặt lại mật khẩu cho tài khoản người dùng")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(id, request.getNewPassword());
        return ResponseEntity.ok(ApiResponse.success(null, "Đặt lại mật khẩu thành công"));
    }

    private String getAuthenticatedUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : null;
    }
}
