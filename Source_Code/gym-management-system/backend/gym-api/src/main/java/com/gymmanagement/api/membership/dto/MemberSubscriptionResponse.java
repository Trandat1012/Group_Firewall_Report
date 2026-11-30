package com.gymmanagement.api.membership.dto;

import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record MemberSubscriptionResponse(
        UUID id,
        String packageName,
        int durationDays,
        LocalDate startDate,
        LocalDate endDate,
        int remainingPtSessions,
        int frozenDaysTotal,
        SubscriptionStatus status,
        Instant purchasedAt) {

    public static MemberSubscriptionResponse from(MemberSubscription sub) {
        return new MemberSubscriptionResponse(
                sub.getId(),
                sub.getMembershipPackage().getName(),
                sub.getMembershipPackage().getDurationDays(),
                sub.getStartDate(),
                sub.getEndDate(),
                sub.getRemainingPtSessions(),
                sub.getFrozenDaysTotal(),
                sub.getStatus(),
                sub.getPurchasedAt());
    }
}
