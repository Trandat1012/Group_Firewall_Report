package com.gymmanagement.api.membership.dto;

import com.gymmanagement.api.membership.entity.PackageStatus;
import jakarta.validation.constraints.NotNull;

public record MembershipPackageStatusRequest(
        @NotNull(message = "Trạng thái không được để trống")
        PackageStatus status) {
}
