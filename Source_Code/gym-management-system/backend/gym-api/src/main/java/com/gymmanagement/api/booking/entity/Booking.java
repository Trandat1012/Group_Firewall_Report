package com.gymmanagement.api.booking.entity;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.shared.entity.BaseEntity;
import com.gymmanagement.api.trainer.entity.Trainer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "bookings", indexes = {
        @Index(name = "idx_bookings_scheduled_start", columnList = "scheduled_start_at"),
        @Index(name = "idx_bookings_member_start", columnList = "member_id,scheduled_start_at"),
        @Index(name = "idx_bookings_trainer_start", columnList = "trainer_id,scheduled_start_at"),
        @Index(name = "idx_bookings_subscription_status", columnList = "subscription_id,status")
})
public class Booking extends BaseEntity {
    public static final Duration SESSION_DURATION = Duration.ofMinutes(60);
    public static final Duration MEMBER_CANCELLATION_CUTOFF = Duration.ofMinutes(60);

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    private Trainer trainer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private MemberSubscription subscription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "availability_id", nullable = false)
    private PTAvailability availability;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by")
    private AppUser cancelledBy;

    @Column(name = "scheduled_start_at", nullable = false)
    private Instant scheduledStartAt;

    @Column(name = "scheduled_end_at", nullable = false)
    private Instant scheduledEndAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "rejected_at")
    private Instant rejectedAt;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason", columnDefinition = "TEXT")
    private String cancelReason;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "member_notes", columnDefinition = "TEXT")
    private String memberNotes;

    protected Booking() {
    }

    public Booking(Member member, Trainer trainer, MemberSubscription subscription, PTAvailability availability) {
        this(member, trainer, subscription, availability, null);
    }

    public Booking(Member member, Trainer trainer, MemberSubscription subscription, PTAvailability availability, String memberNotes) {
        this.member = member;
        this.trainer = trainer;
        this.subscription = subscription;
        this.availability = availability;
        this.memberNotes = memberNotes;
        this.scheduledStartAt = availability.getStartAt();
        this.scheduledEndAt = scheduledStartAt.plus(SESSION_DURATION);
        this.status = BookingStatus.PENDING;
    }

    public Member getMember() { return member; }
    public Trainer getTrainer() { return trainer; }
    public MemberSubscription getSubscription() { return subscription; }
    public PTAvailability getAvailability() { return availability; }
    public AppUser getCancelledBy() { return cancelledBy; }
    public Instant getScheduledStartAt() { return scheduledStartAt; }
    public Instant getScheduledEndAt() { return scheduledEndAt; }
    public BookingStatus getStatus() { return status; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public Instant getRejectedAt() { return rejectedAt; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCancelledAt() { return cancelledAt; }
    public String getCancelReason() { return cancelReason; }
    public Instant getCompletedAt() { return completedAt; }
    public String getMemberNotes() { return memberNotes; }

    public void confirm(Instant instant) {
        requireStatus(BookingStatus.PENDING);
        status = BookingStatus.CONFIRMED;
        confirmedAt = instant;
    }

    public void reject(String reason, Instant instant) {
        requireStatus(BookingStatus.PENDING);
        status = BookingStatus.REJECTED;
        rejectedAt = instant;
        rejectionReason = reason;
    }

    public void cancelByMember(AppUser memberAccount, String reason, Instant instant) {
        if (instant.isAfter(scheduledStartAt.minus(MEMBER_CANCELLATION_CUTOFF))) {
            throw new IllegalStateException("Lịch tập phải được hủy trước giờ bắt đầu ít nhất 60 phút");
        }
        requireCancellable();
        status = BookingStatus.CANCELLED_BY_MEMBER;
        cancelledBy = memberAccount;
        cancelledAt = instant;
        cancelReason = reason;
    }

    public void cancelByTrainer(AppUser trainerAccount, String reason, Instant instant) {
        if (!instant.isBefore(scheduledStartAt)) {
            throw new IllegalStateException("Huấn luyện viên chỉ có thể hủy trước khi buổi tập bắt đầu");
        }
        requireCancellable();
        status = BookingStatus.CANCELLED_BY_TRAINER;
        cancelledBy = trainerAccount;
        cancelledAt = instant;
        cancelReason = reason;
    }

    public void expire(Instant instant) {
        requireStatus(BookingStatus.PENDING);
        if (instant.isBefore(scheduledStartAt)) {
            throw new IllegalStateException("Không thể đánh dấu hết hạn cho lịch tập chưa đến giờ");
        }
        status = BookingStatus.EXPIRED;
    }

    public void complete(Instant instant) {
        requireStatus(BookingStatus.CONFIRMED);
        status = BookingStatus.COMPLETED;
        completedAt = instant;
        subscription.consumePtSession();
    }

    private void requireStatus(BookingStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Trạng thái lịch tập phải là " + expected);
        }
    }

    private void requireCancellable() {
        if (status != BookingStatus.PENDING && status != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Chỉ có thể hủy lịch đang chờ hoặc đã xác nhận");
        }
    }
}
