package com.gymmanagement.api.auth.dto;

public record LoginResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        boolean mustChangePassword,
        AuthUserResponse user) {
}
