package com.gymmanagement.api.auth.dto;

public record RefreshTokenResponse(String accessToken, String refreshToken, String tokenType, long expiresIn) {
}
