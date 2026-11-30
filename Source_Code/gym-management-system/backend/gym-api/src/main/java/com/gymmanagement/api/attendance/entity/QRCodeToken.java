package com.gymmanagement.api.attendance.entity;

import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.shared.entity.BaseEntity;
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
@Table(name = "qr_code_tokens")
public class QRCodeToken extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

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

    protected QRCodeToken() {
    }

    public QRCodeToken(Member member, String tokenHash, Instant generatedAt, Instant expiresAt) {
        this.member = member;
        this.tokenHash = tokenHash;
        this.generatedAt = generatedAt;
        this.expiresAt = expiresAt;
        this.status = QRCodeStatus.ACTIVE;
    }

    public Member getMember() { return member; }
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
