package com.restaurant.erp.user.service;

import com.restaurant.erp.branch.entity.Branch;
import com.restaurant.erp.branch.repository.BranchRepository;
import com.restaurant.erp.common.exception.BusinessException;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.security.CustomUserDetailsService;
import com.restaurant.erp.security.jwt.JwtProvider;
import com.restaurant.erp.user.dto.request.CreateUserRequest;
import com.restaurant.erp.user.dto.request.LoginRequest;
import com.restaurant.erp.user.dto.request.RefreshTokenRequest;
import com.restaurant.erp.user.dto.request.RegisterRequest;
import com.restaurant.erp.user.dto.request.UpdateUserRequest;
import com.restaurant.erp.user.dto.response.AuthResponse;
import com.restaurant.erp.user.dto.response.UserResponse;
import com.restaurant.erp.user.entity.User;
import com.restaurant.erp.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service quản lý tài khoản người dùng, phân quyền (Role-based Access Control - RBAC)
 * và xác thực JWT token (Authentication & Authorization).
 */
@Service
@RequiredArgsConstructor
public class UserService {

    // Restrict admin user creation/updates to internal ERP roles aligned with the 3-FE architecture
    private static final Set<User.UserRole> MANAGED_ROLES = EnumSet.of(
            User.UserRole.ADMIN,
            User.UserRole.MANAGER,
            User.UserRole.CASHIER,
            User.UserRole.WAITER,
            User.UserRole.CHEF
    );

    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final CustomUserDetailsService userDetailsService;
    private final JwtProvider jwtProvider;

    /**
     * Xác thực đăng nhập tài khoản bằng Username hoặc Email và mật khẩu.
     * Cấp phát cặp Access Token và Refresh Token cho phiên làm việc.
     *
     * @param request Dữ liệu đăng nhập gồm identifier (username/email) và password
     * @return AuthResponse chứa token JWT, refreshToken và thông tin UserResponse
     */
    public AuthResponse loginUser(LoginRequest request) {
        String identifier = request.getIdentifier();
        if (identifier == null || identifier.isBlank()) {
            throw new BusinessException("Vui lòng nhập tên đăng nhập hoặc email");
        }

        User user = userRepository.findByUsernameOrEmail(identifier)
                .orElseThrow(() -> new ResourceNotFoundException("Tài khoản không tồn tại: " + identifier));

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getUsername(), request.getPassword())
        );

        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getUsername());
        String jwtToken = jwtProvider.generateToken(userDetails);
        String refreshToken = jwtProvider.generateRefreshToken(userDetails);

        return AuthResponse.builder()
                .token(jwtToken)
                .refreshToken(refreshToken)
                .user(mapToResponse(user))
                .build();
    }

    /**
     * Cấp phát Access Token mới khi token hiện tại hết hạn dựa trên Refresh Token hợp lệ.
     *
     * @param request Dữ liệu chứa chuỗi refreshToken
     * @return AuthResponse token mới và thông tin người dùng
     */
    public AuthResponse refreshTokenUser(RefreshTokenRequest request) {
        String token = request.getRefreshToken();
        if (token == null || token.isBlank()) {
            throw new BusinessException("Refresh token không được để trống");
        }
        String username = jwtProvider.extractUsername(token);
        UserDetails userDetails = userDetailsService.loadUserByUsername(username);
        if (!jwtProvider.validateToken(token, userDetails)) {
            throw new BusinessException("Refresh token không hợp lệ hoặc đã hết hạn");
        }
        String newToken = jwtProvider.generateToken(userDetails);
        User user = userRepository.findByUsernameOrEmail(username)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại: " + username));
        return AuthResponse.builder()
                .token(newToken)
                .refreshToken(token)
                .user(mapToResponse(user))
                .build();
    }

    /**
     * Đăng ký tài khoản người dùng hoặc nhân sự mới trong hệ thống.
     * Mật khẩu được mã hóa an toàn qua BCrypt trước khi lưu trữ.
     *
     * @param request Dữ liệu đăng ký (username, password, fullName, phoneNumber, vai trò, chi nhánh)
     * @return UserResponse thông tin tài khoản vừa tạo
     */
    @Transactional
    public UserResponse registerUser(RegisterRequest request) {
        String identifier = request.getUsername();
        if (identifier == null || identifier.isBlank()) {
            throw new BusinessException("Vui lòng nhập tên đăng nhập hoặc email");
        }

        if (userRepository.findByUsernameOrEmail(identifier).isPresent()) {
            throw new BusinessException("Tên đăng nhập đã tồn tại: " + identifier);
        }

        Branch branch = null;
        if (request.getBranchId() != null) {
            branch = branchRepository.findById(request.getBranchId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + request.getBranchId()));
        }

        String encodedPassword = passwordEncoder.encode(request.getPassword());
        User user = User.builder()
                .branch(branch)
                .fullName(request.getFullName().trim())
                .username(identifier)
                .password(encodedPassword)
                .phoneNumber(request.getPhoneNumber() != null ? request.getPhoneNumber().trim() : null)
                .role(request.getRole() != null ? request.getRole() : User.UserRole.CUSTOMER)
                .pinCode(request.getPinCode())
                .isActive(true)
                .status("ACTIVE")
                .createdAt(ZonedDateTime.now())
                .updatedAt(ZonedDateTime.now())
                .build();

        return mapToResponse(userRepository.save(user));
    }

    public List<User.UserRole> getManagedRoles() {
        return List.of(
                User.UserRole.ADMIN,
                User.UserRole.MANAGER,
                User.UserRole.CASHIER,
                User.UserRole.WAITER,
                User.UserRole.CHEF
        );
    }

    @Transactional
    public UserResponse createManagedUser(CreateUserRequest request) {
        String normalizedUsername = request.getUsername().trim();
        if (userRepository.findByUsernameOrEmail(normalizedUsername).isPresent()) {
            throw new BusinessException("Tên đăng nhập đã tồn tại: " + normalizedUsername);
        }

        validateManagedRole(request.getRole());

        Branch branch = resolveBranch(request.getBranchId(), request.getRole());
        boolean activeFlag = request.getIsActive() == null || request.getIsActive();
        String phone = normalizeNullable(request.getPhoneNumber());
        String pin = normalizeNullable(request.getPinCode());

        User user = User.builder()
                .branch(branch)
                .fullName(request.getFullName().trim())
                .username(normalizedUsername)
                .password(passwordEncoder.encode(request.getPassword()))
                .phoneNumber(phone)
                .role(request.getRole())
                .pinCode(pin)
                .isActive(activeFlag)
                .status(activeFlag ? "ACTIVE" : "INACTIVE")
                .createdAt(ZonedDateTime.now())
                .updatedAt(ZonedDateTime.now())
                .build();

        return mapToResponse(userRepository.save(user));
    }

    public List<UserResponse> getAllUserResponses() {
        return getAllUserResponses(null, null, null, null);
    }

    public List<UserResponse> getAllUserResponses(
            String keyword,
            User.UserRole role,
            Integer branchId,
            Boolean isActive) {
        String loweredKeyword = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";

        return userRepository.findAll().stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> branchId == null || (u.getBranch() != null && branchId.equals(u.getBranch().getId())))
                .filter(u -> isActive == null || isActive.equals(u.getIsActive()))
                .filter(u -> {
                    if (loweredKeyword.isEmpty()) return true;
                    String fullName = u.getFullName() != null ? u.getFullName().toLowerCase(Locale.ROOT) : "";
                    String username = u.getUsername() != null ? u.getUsername().toLowerCase(Locale.ROOT) : "";
                    String phone = u.getPhoneNumber() != null ? u.getPhoneNumber().toLowerCase(Locale.ROOT) : "";
                    return fullName.contains(loweredKeyword)
                            || username.contains(loweredKeyword)
                            || phone.contains(loweredKeyword);
                })
                .sorted(Comparator.comparing(User::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Lấy thông tin chi tiết của một người dùng theo ID.
     *
     * @param id ID của người dùng
     * @return UserResponse thông tin người dùng
     */
    public UserResponse getUserResponseById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với ID: " + id));
        return mapToResponse(user);
    }

    /**
     * Lấy thông tin người dùng hiện tại theo tên đăng nhập (Username).
     *
     * @param username Tên đăng nhập người dùng
     * @return UserResponse thông tin người dùng
     */
    public UserResponse getUserResponseByUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với tên đăng nhập: " + username));
        return mapToResponse(user);
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        return updateUser(id, request, null);
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request, String actingUsername) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với ID: " + id));

        boolean isSelf = actingUsername != null && actingUsername.equalsIgnoreCase(user.getUsername());

        if (request.getRole() != null) {
            validateManagedRole(request.getRole());
            if (isSelf && request.getRole() != User.UserRole.ADMIN) {
                throw new BusinessException("Không thể tự hạ quyền tài khoản Quản trị viên đang đăng nhập");
            }
            user.setRole(request.getRole());
        }

        if (request.getIsActive() != null) {
            if (isSelf && Boolean.FALSE.equals(request.getIsActive())) {
                throw new BusinessException("Không thể tự khóa tài khoản đang đăng nhập");
            }
            user.setIsActive(request.getIsActive());
            user.setStatus(request.getIsActive() ? "ACTIVE" : "INACTIVE");
        }

        user.setFullName(request.getFullName().trim());
        if (request.getPhoneNumber() != null) {
            user.setPhoneNumber(normalizeNullable(request.getPhoneNumber()));
        }
        if (request.getPinCode() != null) {
            user.setPinCode(normalizeNullable(request.getPinCode()));
        }
        user.setUpdatedAt(ZonedDateTime.now());

        if (request.getBranchId() != null) {
            Branch branch = branchRepository.findById(request.getBranchId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + request.getBranchId()));
            user.setBranch(branch);
        }

        return mapToResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUserStatus(Long id, Boolean isActive, String actingUsername) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với ID: " + id));

        boolean isSelf = actingUsername != null && actingUsername.equalsIgnoreCase(user.getUsername());
        if (isSelf && Boolean.FALSE.equals(isActive)) {
            throw new BusinessException("Không thể tự khóa tài khoản đang đăng nhập");
        }

        user.setIsActive(isActive);
        user.setStatus(Boolean.TRUE.equals(isActive) ? "ACTIVE" : "INACTIVE");
        user.setUpdatedAt(ZonedDateTime.now());
        return mapToResponse(userRepository.save(user));
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với ID: " + id));

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(ZonedDateTime.now());
        userRepository.save(user);
    }

    private void validateManagedRole(User.UserRole role) {
        if (role == null || !MANAGED_ROLES.contains(role)) {
            throw new BusinessException("Vai trò không nằm trong danh sách quản lý nội bộ: " + role);
        }
    }

    private Branch resolveBranch(Integer branchId, User.UserRole role) {
        if (branchId != null) {
            return branchRepository.findById(branchId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + branchId));
        }
        if (role != User.UserRole.ADMIN) {
            throw new BusinessException("Vui lòng chọn chi nhánh trực thuộc cho vai trò " + role.name());
        }
        return null;
    }

    private String normalizeNullable(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Chuyển đổi thực thể User sang UserResponse DTO để trả về Client.
     *
     * @param user Thực thể User
     * @return UserResponse DTO
     */
    public UserResponse mapToResponse(User user) {
        if (user == null) return null;
        String email = user.getUsername().contains("@") ? user.getUsername() : (user.getUsername() + "@restaurant.com");
        return UserResponse.builder()
                .id(user.getId())
                .branchId(user.getBranch() != null ? user.getBranch().getId() : 1)
                .branchName(user.getBranch() != null ? user.getBranch().getName() : "Hệ Thống Trung Tâm")
                .fullName(user.getFullName())
                .username(user.getUsername())
                .email(email)
                .phoneNumber(user.getPhoneNumber())
                .role(user.getRole())
                .isActive(user.getIsActive())
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
