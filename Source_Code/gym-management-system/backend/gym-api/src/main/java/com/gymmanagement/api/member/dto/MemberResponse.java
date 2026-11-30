package com.gymmanagement.api.member.dto;

import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.member.entity.AccountStatus;
import com.gymmanagement.api.member.entity.Gender;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.entity.MembershipStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record MemberResponse(
        UUID id,
        UUID accountId,
        String fullName,
        String phone,
        String email,
        LocalDate birthDate,
        Gender gender,
        String citizenId,
        String address,
        String avatarUrl,
        String notes,
        UserRole role,
        AccountStatus accountStatus,
        String currentPackageName,
        String currentPackageStatus,
        MembershipStatus membershipStatus,
        LocalDate membershipEndDate,
        boolean mustChangePassword,
        Instant createdAt,
        Instant updatedAt) {

    public static MemberResponse from(Member member) {
        return from(member, null);
    }

    public static MemberResponse from(
            Member member,
            com.gymmanagement.api.membership.entity.MemberSubscription subscription) {
        return new MemberResponse(
                member.getId(),
                member.getAccount().getId(),
                member.getFullName(),
                member.getPhone(),
                member.getEmail(),
                member.getBirthDate(),
                member.getGender(),
                member.getCitizenId(),
                member.getAddress(),
                member.getAvatarUrl(),
                member.getNotes(),
                member.getAccount().getRole(),
                accountStatus(member),
                subscription == null ? null : subscription.getMembershipPackage().getName(),
                subscription == null ? null : subscription.getStatus().name(),
                membershipStatus(subscription, member.getMembershipEndDate()),
                subscription == null ? member.getMembershipEndDate() : subscription.getEndDate(),
                member.getAccount().isMustChangePassword(),
                member.getCreatedAt(),
                member.getUpdatedAt());
    }

    private static AccountStatus accountStatus(Member member) {
        if (member.getAccount().isLocked() || !member.getAccount().isEnabled()) {
            return AccountStatus.LOCKED;
        }
        return AccountStatus.ACTIVE;
    }

    private static MembershipStatus membershipStatus(
            com.gymmanagement.api.membership.entity.MemberSubscription subscription,
            LocalDate fallbackEndDate) {
        if (subscription != null
                && subscription.getStatus() == com.gymmanagement.api.membership.entity.SubscriptionStatus.ON_HOLD) {
            return MembershipStatus.ACTIVE;
        }
        LocalDate endDate = subscription == null ? fallbackEndDate : subscription.getEndDate();
        if (endDate == null) {
            return MembershipStatus.NO_PACKAGE;
        }
        LocalDate today = LocalDate.now();
        if (endDate.isBefore(today)) {
            return MembershipStatus.EXPIRED;
        }
        if (!endDate.isAfter(today.plusDays(7))) {
            return MembershipStatus.EXPIRING_SOON;
        }
        return MembershipStatus.ACTIVE;
    }
}
