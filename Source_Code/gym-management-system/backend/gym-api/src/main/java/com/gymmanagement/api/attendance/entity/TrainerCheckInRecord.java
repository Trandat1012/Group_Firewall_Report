package com.gymmanagement.api.attendance.entity;

import com.gymmanagement.api.shared.entity.BaseEntity;
import com.gymmanagement.api.trainer.entity.Trainer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "trainer_check_in_records", indexes = {
        @Index(name = "idx_trainer_check_in_open", columnList = "trainer_id,check_out_time"),
        @Index(name = "idx_trainer_check_in_time", columnList = "check_in_time")
})
public class TrainerCheckInRecord extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    private Trainer trainer;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "qr_token_id", nullable = false, unique = true)
    private TrainerQRCodeToken qrToken;

    @Column(name = "check_in_time", nullable = false)
    private Instant checkInTime;

    @Column(name = "check_out_time")
    private Instant checkOutTime;

    @Column(name = "gate", nullable = false, length = 50)
    private String gate;

    protected TrainerCheckInRecord() {
    }

    public TrainerCheckInRecord(
            Trainer trainer,
            TrainerQRCodeToken qrToken,
            String gate,
            Instant checkInTime) {
        this.trainer = trainer;
        this.qrToken = qrToken;
        this.gate = gate == null || gate.isBlank() ? "Quầy lễ tân" : gate.trim();
        this.checkInTime = checkInTime;
    }

    public Trainer getTrainer() { return trainer; }
    public TrainerQRCodeToken getQrToken() { return qrToken; }
    public Instant getCheckInTime() { return checkInTime; }
    public Instant getCheckOutTime() { return checkOutTime; }
    public String getGate() { return gate; }

    public void checkOut(Instant instant) {
        if (checkOutTime != null) {
            throw new IllegalStateException("Lượt check-in của huấn luyện viên đã kết thúc");
        }
        checkOutTime = instant;
    }
}
