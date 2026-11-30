package com.gymmanagement.api.attendance.entity;

import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.shared.entity.BaseEntity;
import com.gymmanagement.api.staff.entity.Receptionist;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "check_in_records", indexes = {
        @Index(name = "idx_check_in_records_time", columnList = "check_in_time"),
        @Index(name = "idx_check_in_records_member_time", columnList = "member_id,check_in_time")
})
public class CheckInRecord extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private MemberSubscription subscription;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performed_by")
    private Receptionist performedBy;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "qr_token_id", unique = true)
    private QRCodeToken qrToken;

    @Column(name = "check_in_time", nullable = false)
    private Instant checkInTime;

    @Column(name = "check_out_time")
    private Instant checkOutTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CheckInMethod method;

    @Column(name = "manual_reason", columnDefinition = "TEXT")
    private String manualReason;

    @Column(name = "gate", length = 50)
    private String gate;

    @Column(name = "area", length = 100)
    private String area;

    protected CheckInRecord() {
    }

    public CheckInRecord(
            Member member,
            MemberSubscription subscription,
            QRCodeToken qrToken,
            Instant checkInTime) {
        this(member, subscription, qrToken, "Cổng chính", "Khu tập chung", checkInTime);
    }

    public CheckInRecord(
            Member member,
            MemberSubscription subscription,
            QRCodeToken qrToken,
            String gate,
            String area,
            Instant checkInTime) {
        this.member = member;
        this.subscription = subscription;
        this.qrToken = qrToken;
        this.gate = gate != null && !gate.isBlank() ? gate : "Cổng chính";
        this.area = area != null && !area.isBlank() ? area : "Khu tập chung";
        this.checkInTime = checkInTime;
        this.method = CheckInMethod.QR;
    }

    public CheckInRecord(
            Member member,
            MemberSubscription subscription,
            Receptionist performedBy,
            String manualReason,
            Instant checkInTime) {
        this(member, subscription, performedBy, manualReason, "Cổng chính", "Khu tập chung", checkInTime);
    }

    public CheckInRecord(
            Member member,
            MemberSubscription subscription,
            Receptionist performedBy,
            String manualReason,
            String gate,
            String area,
            Instant checkInTime) {
        this.member = member;
        this.subscription = subscription;
        this.performedBy = performedBy;
        this.manualReason = manualReason;
        this.gate = gate != null && !gate.isBlank() ? gate : "Cổng chính";
        this.area = area != null && !area.isBlank() ? area : "Khu tập chung";
        this.checkInTime = checkInTime;
        this.method = CheckInMethod.MANUAL;
    }

    public Member getMember() { return member; }
    public MemberSubscription getSubscription() { return subscription; }
    public Receptionist getPerformedBy() { return performedBy; }
    public QRCodeToken getQrToken() { return qrToken; }
    public Instant getCheckInTime() { return checkInTime; }
    public Instant getCheckOutTime() { return checkOutTime; }
    public CheckInMethod getMethod() { return method; }
    public String getManualReason() { return manualReason; }
    public String getGate() { return gate != null && !gate.isBlank() ? gate : "Cổng chính"; }
    public String getArea() { return area != null && !area.isBlank() ? area : "Khu tập chung"; }
    public void setGate(String gate) { this.gate = gate; }
    public void setArea(String area) { this.area = area; }

    public void checkOut(Instant instant) {
        if (checkOutTime != null) {
            throw new IllegalStateException("Lượt check-in này đã được kết thúc");
        }
        checkOutTime = instant;
    }
}
