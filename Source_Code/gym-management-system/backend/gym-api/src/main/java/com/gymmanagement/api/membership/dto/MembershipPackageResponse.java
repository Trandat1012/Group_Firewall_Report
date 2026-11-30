package com.gymmanagement.api.membership.dto;

import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.entity.PackageStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MembershipPackageResponse(
        UUID id,
        String packageCode,
        String name,
        String description,
        int durationDays,
        BigDecimal price,
        int ptSessionsIncluded,
        PackageStatus status,
        Instant createdAt) {

    public static MembershipPackageResponse from(MembershipPackage pkg) {
        return new MembershipPackageResponse(
                pkg.getId(),
                pkg.getPackageCode(),
                pkg.getName(),
                pkg.getDescription(),
                pkg.getDurationDays(),
                pkg.getPrice(),
                pkg.getPtSessionsIncluded(),
                pkg.getStatus(),
                pkg.getCreatedAt());
    }
}
