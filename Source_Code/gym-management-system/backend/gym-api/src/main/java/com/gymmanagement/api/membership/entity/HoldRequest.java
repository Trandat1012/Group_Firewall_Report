package com.gymmanagement.api.membership.entity;

import com.gymmanagement.api.shared.entity.BaseEntity;
import com.gymmanagement.api.staff.entity.Admin;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "hold_requests")
public class HoldRequest extends BaseEntity {
    public static final int MIN_HOLD_MONTHS = 6;
    public static final int MAX_HOLD_MONTHS = 12;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private MemberSubscription subscription;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "processed_by")
    private Admin processedBy;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "requested_start_date", nullable = false)
    private LocalDate requestedStartDate;

    @Column(name = "requested_end_date", nullable = false)
    private LocalDate requestedEndDate;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private HoldRequestStatus status;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(name = "admin_note", columnDefinition = "TEXT")
    private String adminNote;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "ended_early_at")
    private Instant endedEarlyAt;

    @Column(name = "actual_end_date")
    private LocalDate actualEndDate;

    protected HoldRequest() {
    }

    public HoldRequest(
            MemberSubscription subscription,
            LocalDate requestedStartDate,
            LocalDate requestedEndDate,
            String reason) {
        if (requestedEndDate.isBefore(requestedStartDate)) {
            throw new IllegalArgumentException("Ngày kết thúc bảo lưu không được trước ngày bắt đầu");
        }
        if (requestedEndDate.isBefore(requestedStartDate.plusMonths(MIN_HOLD_MONTHS))) {
            throw new IllegalArgumentException("Thời gian bảo lưu tối thiểu là 6 tháng");
        }
        if (requestedEndDate.isAfter(requestedStartDate.plusMonths(MAX_HOLD_MONTHS))) {
            throw new IllegalArgumentException("Thời gian bảo lưu tối đa là 1 năm");
        }
        this.subscription = subscription;
        this.submittedAt = Instant.now();
        this.requestedStartDate = requestedStartDate;
        this.requestedEndDate = requestedEndDate;
        this.reason = reason;
        this.status = HoldRequestStatus.PENDING;
    }

    public MemberSubscription getSubscription() { return subscription; }
    public Admin getProcessedBy() { return processedBy; }
    public Instant getSubmittedAt() { return submittedAt; }
    public LocalDate getRequestedStartDate() { return requestedStartDate; }
    public LocalDate getRequestedEndDate() { return requestedEndDate; }
    public String getReason() { return reason; }
    public HoldRequestStatus getStatus() { return status; }
    public Instant getProcessedAt() { return processedAt; }
    public String getAdminNote() { return adminNote; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getEndedEarlyAt() { return endedEarlyAt; }
    public LocalDate getActualEndDate() { return actualEndDate; }
    public boolean isEndedEarly() { return endedEarlyAt != null; }

    public boolean isActiveOn(LocalDate date) {
        return status == HoldRequestStatus.APPROVED
                && endedEarlyAt == null
                && !date.isBefore(requestedStartDate)
                && !date.isAfter(requestedEndDate);
    }

    public boolean isUpcomingOn(LocalDate date) {
        return status == HoldRequestStatus.APPROVED
                && endedEarlyAt == null
                && date.isBefore(requestedStartDate);
    }

    public boolean isFinishedOn(LocalDate date) {
        return endedEarlyAt != null || date.isAfter(requestedEndDate);
    }

    public void approve(Admin admin, String note, Instant instant, LocalDate today) {
        if (status != HoldRequestStatus.PENDING) {
            throw new IllegalStateException("Chỉ có thể duyệt yêu cầu đang chờ xử lý");
        }
        if (today.isAfter(requestedEndDate)) {
            throw new IllegalStateException("Đơn bảo lưu đã quá thời hạn, không thể duyệt");
        }
        processedBy = admin;
        adminNote = note;
        processedAt = instant;
        status = HoldRequestStatus.APPROVED;
        subscription.applyApprovedHold(requestedStartDate, requestedEndDate, today);
    }

    public void reject(Admin admin, String rejectionReason, Instant instant) {
        if (status != HoldRequestStatus.PENDING) {
            throw new IllegalStateException("Chỉ có thể từ chối yêu cầu đang chờ xử lý");
        }
        processedBy = admin;
        this.rejectionReason = rejectionReason;
        processedAt = instant;
        status = HoldRequestStatus.REJECTED;
    }

    public void endEarly(LocalDate resumeDate, Instant instant) {
        if (status != HoldRequestStatus.APPROVED || endedEarlyAt != null) {
            throw new IllegalStateException("Yêu cầu bảo lưu không thể kết thúc sớm");
        }
        if (resumeDate.isAfter(requestedEndDate)) {
            throw new IllegalStateException("Thời gian bảo lưu đã kết thúc");
        }
        if (resumeDate.isBefore(requestedStartDate)) {
            long totalDays = java.time.temporal.ChronoUnit.DAYS.between(
                    requestedStartDate, requestedEndDate) + 1;
            subscription.cancelUpcomingHold(totalDays);
            actualEndDate = null;
            endedEarlyAt = instant;
            adminNote = "Đã hủy bảo lưu trước ngày bắt đầu (" + resumeDate + ")";
            return;
        }
        long unusedDays = java.time.temporal.ChronoUnit.DAYS.between(
                resumeDate, requestedEndDate) + 1;
        subscription.finishApprovedHoldEarly(unusedDays);
        actualEndDate = resumeDate.minusDays(1);
        endedEarlyAt = instant;
        adminNote = "Đã kết thúc bảo lưu sớm ngày " + resumeDate;
    }
}
