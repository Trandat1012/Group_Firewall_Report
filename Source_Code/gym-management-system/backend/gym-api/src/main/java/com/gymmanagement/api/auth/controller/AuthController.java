package com.gymmanagement.api.auth.controller;

import com.gymmanagement.api.auth.dto.AuthUserResponse;
import com.gymmanagement.api.auth.dto.ChangePasswordRequest;
import com.gymmanagement.api.auth.dto.LoginRequest;
import com.gymmanagement.api.auth.dto.ForgotPasswordRequest;
import com.gymmanagement.api.auth.dto.LoginResponse;
import com.gymmanagement.api.auth.dto.LogoutRequest;
import com.gymmanagement.api.auth.dto.RefreshTokenRequest;
import com.gymmanagement.api.auth.dto.RefreshTokenResponse;
import com.gymmanagement.api.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập bằng số điện thoại và mật khẩu")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Cấp lại access token bằng refresh token")
    public RefreshTokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Cấp lại mật khẩu tạm qua email")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Đăng xuất – hủy refresh token")
    public ResponseEntity<Void> logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Đổi mật khẩu, bao gồm lần đăng nhập đầu tiên")
    public ResponseEntity<Void> changePassword(
            Authentication authentication, @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(UUID.fromString(authentication.getName()), request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('MEMBER','TRAINER','RECEPTIONIST','ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Lấy thông tin tài khoản đang đăng nhập")
    public AuthUserResponse me(Authentication authentication) {
        return authService.me(UUID.fromString(authentication.getName()));
    }
}

