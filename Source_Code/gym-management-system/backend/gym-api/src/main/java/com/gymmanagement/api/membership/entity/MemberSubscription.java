package com.gymmanagement.api.membership.entity;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "member_subscriptions", indexes = {
        @Index(name = "idx_subscriptions_member_status_end", columnList = "member_id,status,end_date"),
        @Index(name = "idx_subscriptions_purchased_at", columnList = "purchased_at")
})
public class MemberSubscription extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "package_id", nullable = false)
    private MembershipPackage membershipPackage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private AppUser createdBy;

    @Column(name = "purchased_at", nullable = false)
    private Instant purchasedAt;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "remaining_pt_sessions", nullable = false)
    private int remainingPtSessions;

    @Column(name = "frozen_days_total", nullable = false)
    private int frozenDaysTotal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status;

    protected MemberSubscription() {
    }

    public MemberSubscription(
            Member member,
            MembershipPackage membershipPackage,
            AppUser createdBy,
            LocalDate startDate,
            LocalDate endDate) {
        this(member, membershipPackage, createdBy, startDate, endDate, SubscriptionStatus.ACTIVE);
    }

    public MemberSubscription(
            Member member,
            MembershipPackage membershipPackage,
            AppUser createdBy,
            LocalDate startDate,
            LocalDate endDate,
            SubscriptionStatus initialStatus) {
        this.member = member;
        this.membershipPackage = membershipPackage;
        this.createdBy = createdBy;
        this.purchasedAt = Instant.now();
        this.startDate = startDate;
        this.endDate = endDate;
        this.remainingPtSessions = membershipPackage.getPtSessionsIncluded();
        this.frozenDaysTotal = 0;
        this.status = initialStatus;
    }

    public Member getMember() { return member; }
    public MembershipPackage getMembershipPackage() { return membershipPackage; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getPurchasedAt() { return purchasedAt; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public int getRemainingPtSessions() { return remainingPtSessions; }
    public int getFrozenDaysTotal() { return frozenDaysTotal; }
    public SubscriptionStatus getStatus() { return status; }

    public void setStatus(SubscriptionStatus status) { this.status = status; }

    public void replacePackage(MembershipPackage replacement) {
        this.membershipPackage = replacement;
        this.remainingPtSessions = Math.min(this.remainingPtSessions, replacement.getPtSessionsIncluded());
    }

    public void renew(
            MembershipPackage replacement,
            AppUser renewedBy,
            LocalDate newStartDate,
            LocalDate newEndDate) {
        this.membershipPackage = replacement;
        this.createdBy = renewedBy;
        this.purchasedAt = Instant.now();
        this.startDate = newStartDate;
        this.endDate = newEndDate;
        this.remainingPtSessions = replacement.getPtSessionsIncluded();
        this.frozenDaysTotal = 0;
        this.status = SubscriptionStatus.ACTIVE;
    }

    public void consumePtSession() {
        if (remainingPtSessions <= 0) {
            throw new IllegalStateException("Gói tập không còn lượt PT");
        }
        remainingPtSessions--;
    }

    public void applyApprovedHold(LocalDate requestedStartDate,
                                  LocalDate requestedEndDate,
                                  LocalDate today) {
        long holdDays = java.time.temporal.ChronoUnit.DAYS.between(
                requestedStartDate, requestedEndDate) + 1;
        this.endDate = this.endDate.plusDays(holdDays);
        this.frozenDaysTotal = Math.addExact(this.frozenDaysTotal, Math.toIntExact(holdDays));

        boolean holdStarted = !today.isBefore(requestedStartDate)
                && !today.isAfter(requestedEndDate);
        if (holdStarted) {
            beginApprovedHold();
        }
    }

    public void beginApprovedHold() {
        if (status == SubscriptionStatus.ACTIVE) {
            status = SubscriptionStatus.ON_HOLD;
        }
    }

    public void finishApprovedHold() {
        if (status == SubscriptionStatus.ON_HOLD) {
            status = SubscriptionStatus.ACTIVE;
        }
    }

    public void cancelUpcomingHold(long holdDays) {
        if (status != SubscriptionStatus.ACTIVE) {
            throw new IllegalStateException("Gói tập không ở trạng thái hoạt động");
        }
        if (holdDays <= 0 || holdDays > frozenDaysTotal) {
            throw new IllegalArgumentException("Số ngày hủy bảo lưu không hợp lệ");
        }
        endDate = endDate.minusDays(holdDays);
        frozenDaysTotal = Math.subtractExact(frozenDaysTotal, Math.toIntExact(holdDays));
    }

    public void finishApprovedHoldEarly(long unusedHoldDays) {
        if (status != SubscriptionStatus.ON_HOLD) {
            throw new IllegalStateException("Gói tập hiện không trong thời gian bảo lưu");
        }
        if (unusedHoldDays <= 0 || unusedHoldDays > frozenDaysTotal) {
            throw new IllegalArgumentException("Số ngày kết thúc bảo lưu sớm không hợp lệ");
        }
        endDate = endDate.minusDays(unusedHoldDays);
        frozenDaysTotal = Math.subtractExact(frozenDaysTotal, Math.toIntExact(unusedHoldDays));
        status = SubscriptionStatus.ACTIVE;
    }
}
