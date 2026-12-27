package com.restaurant.erp.user;

import com.restaurant.erp.user.dto.request.LoginRequest;
import com.restaurant.erp.user.dto.request.RefreshTokenRequest;
import com.restaurant.erp.user.dto.response.AuthResponse;
import com.restaurant.erp.user.entity.User;
import com.restaurant.erp.user.repository.UserRepository;
import com.restaurant.erp.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
public class UserServiceTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Test
    void testLoginWithUsername() {
        LoginRequest req = LoginRequest.builder()
                .username("admin")
                .password("123456")
                .build();
        AuthResponse res = userService.loginUser(req);
        assertNotNull(res);
        assertNotNull(res.getToken());
        assertNotNull(res.getUser());
        assertEquals(User.UserRole.ADMIN, res.getUser().getRole());
        System.out.println(">>> LOGIN WITH USERNAME ADMIN SUCCESS: " + res.getUser().getFullName());
    }

    @Test
    void testLoginWithEmailField() {
        LoginRequest req = LoginRequest.builder()
                .email("admin")
                .password("123456")
                .build();
        AuthResponse res = userService.loginUser(req);
        assertNotNull(res);
        assertNotNull(res.getToken());
        assertEquals(User.UserRole.ADMIN, res.getUser().getRole());
        System.out.println(">>> LOGIN WITH EMAIL FIELD SUCCESS: " + res.getUser().getUsername());
    }

    @Test
    void testLoginManager() {
        LoginRequest req = LoginRequest.builder()
                .username("manager")
                .password("123456")
                .build();
        AuthResponse res = userService.loginUser(req);
        assertNotNull(res);
        assertEquals(User.UserRole.MANAGER, res.getUser().getRole());
        System.out.println(">>> LOGIN MANAGER SUCCESS: role=" + res.getUser().getRole());
    }

    @Test
    void testRefreshToken() {
        LoginRequest req = LoginRequest.builder()
                .username("admin")
                .password("123456")
                .build();
        AuthResponse res = userService.loginUser(req);
        assertNotNull(res.getToken());
        assertNotNull(res.getRefreshToken());

        RefreshTokenRequest refreshReq = RefreshTokenRequest.builder()
                .refreshToken(res.getRefreshToken())
                .build();
        AuthResponse refreshRes = userService.refreshTokenUser(refreshReq);
        assertNotNull(refreshRes);
        assertNotNull(refreshRes.getToken());
        System.out.println(">>> REFRESH TOKEN SUCCESS");
    }
}
