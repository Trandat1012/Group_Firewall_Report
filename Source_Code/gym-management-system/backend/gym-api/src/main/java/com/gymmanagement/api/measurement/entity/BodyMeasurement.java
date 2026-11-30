package com.gymmanagement.api.measurement.entity;

import com.gymmanagement.api.booking.entity.TrainingSession;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.shared.entity.BaseEntity;
import com.gymmanagement.api.trainer.entity.Trainer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "body_measurements", indexes = {
        @Index(name = "idx_body_measurements_member_time", columnList = "member_id,measured_at")
})
public class BodyMeasurement extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entered_by")
    private Trainer enteredBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "training_session_id")
    private TrainingSession trainingSession;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt;

    @Column(name = "weight_kg", nullable = false, precision = 6, scale = 2)
    private BigDecimal weightKg;

    @Column(name = "body_fat_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal bodyFatPercent;

    @Column(name = "muscle_mass_kg", nullable = false, precision = 6, scale = 2)
    private BigDecimal muscleMassKg;

    @Column(name = "body_water_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal bodyWaterPercent;

    @Column(name = "protein_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal proteinPercent;

    @Column(columnDefinition = "TEXT")
    private String note;

    protected BodyMeasurement() {
    }

    public BodyMeasurement(
            Member member,
            Trainer enteredBy,
            TrainingSession trainingSession,
            Instant measuredAt,
            BigDecimal weightKg,
            BigDecimal bodyFatPercent,
            BigDecimal muscleMassKg,
            BigDecimal bodyWaterPercent,
            BigDecimal proteinPercent,
            String note) {
        requireNonNegative(weightKg, "Cân nặng");
        requireNonNegative(muscleMassKg, "Khối lượng cơ");
        requirePercentage(bodyFatPercent, "Tỷ lệ mỡ");
        requirePercentage(bodyWaterPercent, "Tỷ lệ nước");
        requirePercentage(proteinPercent, "Tỷ lệ protein");
        this.member = member;
        this.enteredBy = enteredBy;
        this.trainingSession = trainingSession;
        this.measuredAt = measuredAt;
        this.weightKg = weightKg;
        this.bodyFatPercent = bodyFatPercent;
        this.muscleMassKg = muscleMassKg;
        this.bodyWaterPercent = bodyWaterPercent;
        this.proteinPercent = proteinPercent;
        this.note = note;
    }

    public Member getMember() { return member; }
    public Trainer getEnteredBy() { return enteredBy; }
    public TrainingSession getTrainingSession() { return trainingSession; }
    public Instant getMeasuredAt() { return measuredAt; }
    public BigDecimal getWeightKg() { return weightKg; }
    public BigDecimal getBodyFatPercent() { return bodyFatPercent; }
    public BigDecimal getMuscleMassKg() { return muscleMassKg; }
    public BigDecimal getBodyWaterPercent() { return bodyWaterPercent; }
    public BigDecimal getProteinPercent() { return proteinPercent; }
    public String getNote() { return note; }

    private static void requireNonNegative(BigDecimal value, String field) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException(field + " phải lớn hơn hoặc bằng 0");
        }
    }

    private static void requirePercentage(BigDecimal value, String field) {
        requireNonNegative(value, field);
        if (value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException(field + " không được vượt quá 100%");
        }
    }
}
