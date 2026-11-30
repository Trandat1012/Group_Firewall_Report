package com.gymmanagement.api.booking.entity;

import com.gymmanagement.api.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "training_sessions")
public class TrainingSession extends BaseEntity {
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false, unique = true)
    private Booking booking;

    @Column(name = "actual_start_at")
    private Instant actualStartAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TrainingSessionStatus status;

    protected TrainingSession() {
    }

    public TrainingSession(Booking booking) {
        this.booking = booking;
        this.status = TrainingSessionStatus.SCHEDULED;
    }

    public Booking getBooking() { return booking; }
    public Instant getActualStartAt() { return actualStartAt; }
    public Instant getCompletedAt() { return completedAt; }
    public String getNote() { return note; }
    public TrainingSessionStatus getStatus() { return status; }

    public void start(Instant instant) {
        if (status != TrainingSessionStatus.SCHEDULED) {
            throw new IllegalStateException("Chỉ có thể bắt đầu buổi tập đã được lên lịch");
        }
        actualStartAt = instant;
        status = TrainingSessionStatus.IN_PROGRESS;
    }

    public void complete(String note, Instant instant) {
        if (status != TrainingSessionStatus.IN_PROGRESS) {
            throw new IllegalStateException("Chỉ có thể hoàn thành buổi tập đang diễn ra");
        }
        this.note = note;
        completedAt = instant;
        status = TrainingSessionStatus.COMPLETED;
        booking.complete(instant);
    }
}
