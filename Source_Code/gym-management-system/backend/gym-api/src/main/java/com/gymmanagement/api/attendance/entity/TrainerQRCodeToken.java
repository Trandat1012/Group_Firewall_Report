package com.gymmanagement.api.attendance.entity;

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
import java.time.Instant;

@Entity
@Table(name = "trainer_qr_code_tokens")
public class TrainerQRCodeToken extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    private Trainer trainer;

    @Column(name = "token_hash", nullable = false, unique = true, length = 128)
    private String tokenHash;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QRCodeStatus status;

    protected TrainerQRCodeToken() {
    }

    public TrainerQRCodeToken(Trainer trainer, String tokenHash, Instant generatedAt, Instant expiresAt) {
        this.trainer = trainer;
        this.tokenHash = tokenHash;
        this.generatedAt = generatedAt;
        this.expiresAt = expiresAt;
        this.status = QRCodeStatus.ACTIVE;
    }

    public Trainer getTrainer() { return trainer; }
    public String getTokenHash() { return tokenHash; }
    public Instant getGeneratedAt() { return generatedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUsedAt() { return usedAt; }
    public QRCodeStatus getStatus() { return status; }

    public boolean isUsableAt(Instant instant) {
        return status == QRCodeStatus.ACTIVE && usedAt == null && expiresAt.isAfter(instant);
    }

    public void markUsed(Instant instant) {
        status = QRCodeStatus.USED;
        usedAt = instant;
    }
}
