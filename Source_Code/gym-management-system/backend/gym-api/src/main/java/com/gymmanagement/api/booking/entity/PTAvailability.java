package com.gymmanagement.api.booking.entity;

import com.gymmanagement.api.shared.entity.BaseEntity;
import com.gymmanagement.api.trainer.entity.Trainer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "pt_availabilities")
public class PTAvailability extends BaseEntity {
    public static final Duration SLOT_DURATION = Duration.ofMinutes(60);

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    private Trainer trainer;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AvailabilityStatus status;

    protected PTAvailability() {
    }

    public PTAvailability(Trainer trainer, Instant startAt) {
        this.trainer = trainer;
        this.startAt = startAt;
        this.endAt = startAt.plus(SLOT_DURATION);
        this.status = AvailabilityStatus.AVAILABLE;
    }

    public Trainer getTrainer() { return trainer; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public AvailabilityStatus getStatus() { return status; }
    public void setStatus(AvailabilityStatus status) { this.status = status; }

    public void updateStartAt(Instant startAt) {
        this.startAt = startAt;
        this.endAt = startAt.plus(SLOT_DURATION);
    }
}
