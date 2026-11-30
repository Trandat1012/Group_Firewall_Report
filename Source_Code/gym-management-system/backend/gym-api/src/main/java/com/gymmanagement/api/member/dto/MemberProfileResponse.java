package com.gymmanagement.api.member.dto;

import com.gymmanagement.api.member.entity.Gender;
import com.gymmanagement.api.member.entity.Member;
import java.time.LocalDate;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonFormat;

import com.gymmanagement.api.measurement.entity.BodyMeasurement;
import java.math.BigDecimal;
import java.math.RoundingMode;

public record MemberProfileResponse(
        UUID id,
        String phone,
        String email,
        String fullName,
        Gender gender,
        @JsonFormat(pattern = "dd/MM/yyyy")
        LocalDate birthDate,
        String address,
        String avatarUrl,
        String memberCode,
        @JsonFormat(pattern = "dd/MM/yyyy")
        LocalDate joinDate,
        Double height,
        Double weight,
        Double bmi,
        String activePackageName,
        String activePackageStatus,
        @JsonFormat(pattern = "dd/MM/yyyy")
        LocalDate membershipEndDate,
        UUID activeSubscriptionId,
        UUID activePackageId
) {
    public static MemberProfileResponse from(Member profile, BodyMeasurement latestMeasurement) {
        return from(profile, latestMeasurement, null);
    }
    public static MemberProfileResponse from(
            Member profile,
            BodyMeasurement latestMeasurement,
            com.gymmanagement.api.membership.entity.MemberSubscription activeSub) {
        Double height = profile.getHeight();
        Double weight = latestMeasurement != null ? latestMeasurement.getWeightKg().doubleValue() : null;
        Double bmi = null;

        if (height != null && weight != null && height > 0) {
            double heightInMeters = height / 100.0;
            double rawBmi = weight / (heightInMeters * heightInMeters);
            bmi = BigDecimal.valueOf(rawBmi).setScale(1, RoundingMode.HALF_UP).doubleValue();
        }

        String packageName = activeSub != null ? activeSub.getMembershipPackage().getName() : null;
        LocalDate endDate = activeSub != null ? activeSub.getEndDate() : null;
        String status = activeSub != null ? activeSub.getStatus().name() : null;
        UUID subId = activeSub != null ? activeSub.getId() : null;
        UUID packId = activeSub != null ? activeSub.getMembershipPackage().getId() : null;

        return new MemberProfileResponse(
                profile.getId(),
                profile.getPhone(),
                profile.getEmail(),
                profile.getFullName(),
                profile.getGender(),
                profile.getBirthDate(),
                profile.getAddress(),
                profile.getAvatarUrl(),
                profile.getMemberCode(),
                profile.getCreatedAt() != null ? java.time.LocalDate.ofInstant(profile.getCreatedAt(), java.time.ZoneId.systemDefault()) : null,
                height,
                weight,
                bmi,
                packageName,
                status,
                endDate,
                subId,
                packId
        );
    }
}
