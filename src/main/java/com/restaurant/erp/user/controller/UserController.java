package com.restaurant.erp.user.controller;

import com.restaurant.erp.common.response.ApiResponse;
import com.restaurant.erp.user.dto.request.LoginRequest;
import com.restaurant.erp.user.dto.request.RefreshTokenRequest;
import com.restaurant.erp.user.dto.request.RegisterRequest;
import com.restaurant.erp.user.dto.request.UpdateUserRequest;
import com.restaurant.erp.user.dto.response.AuthResponse;
import com.restaurant.erp.user.dto.response.UserResponse;
import com.restaurant.erp.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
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
    @Operation(summary = "Lấy danh sách người dùng")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAllUsers() {
        return ResponseEntity.ok(ApiResponse.success(userService.getAllUserResponses()));
    }

    @GetMapping("/api/users/{id}")
    @Operation(summary = "Lấy chi tiết người dùng theo ID")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(userService.getUserResponseById(id)));
    }

    @PutMapping("/api/users/{id}")
    @Operation(summary = "Cập nhật thông tin người dùng")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request) {
        return ResponseEntity.ok(ApiResponse.success(userService.updateUser(id, request), "Cập nhật thông tin người dùng thành công"));
    }
}
