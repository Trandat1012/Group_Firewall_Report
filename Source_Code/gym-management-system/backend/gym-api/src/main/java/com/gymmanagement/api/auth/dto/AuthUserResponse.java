package com.gymmanagement.api.auth.dto;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import java.util.UUID;

public record AuthUserResponse(UUID id, String fullName, String phone, String email, UserRole role) {
    public static AuthUserResponse from(AppUser user) {
        String fullName = user.getDisplayName();
        if (fullName == null || fullName.isBlank()) {
            fullName = switch (user.getRole()) {
                case ADMIN -> "Quản trị viên";
                case RECEPTIONIST -> "Nhân viên lễ tân";
                case TRAINER -> "Huấn luyện viên";
                case MEMBER -> "Hội viên";
            };
        }
        return new AuthUserResponse(user.getId(), fullName, user.getPhone(), user.getEmail(), user.getRole());
    }
}
