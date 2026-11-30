package com.gymmanagement.api.member.entity;

import com.gymmanagement.api.auth.entity.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Index;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "members", indexes = {
        @Index(name = "idx_members_phone", columnList = "phone"),
        @Index(name = "idx_members_created_at", columnList = "created_at")
})
public class Member {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "member_code", nullable = false, unique = true, length = 30)
    private String memberCode;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Gender gender;

    @Column(name = "citizen_id", unique = true, length = 20)
    private String citizenId;

    @Column(length = 500)
    private String address;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "membership_end_date")
    private LocalDate membershipEndDate;

    @Column
    private Double height;

    @Column(nullable = false)
    private boolean active = true;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private AppUser account;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Member() {
    }

    public Member(
            String fullName,
            String phone,
            String email,
            LocalDate birthDate,
            Gender gender,
            String citizenId,
            String address,
            String avatarUrl,
            AppUser account) {
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.birthDate = birthDate;
        this.gender = gender;
        this.citizenId = citizenId;
        this.address = address;
        this.avatarUrl = avatarUrl;
        this.account = account;
    }

    @PrePersist
    void onCreate() {
        if (memberCode == null) {
            memberCode = "MEM-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        }
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getMemberCode() { return memberCode; }
    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public LocalDate getBirthDate() { return birthDate; }
    public Gender getGender() { return gender; }
    public String getCitizenId() { return citizenId; }
    public String getAddress() { return address; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getNotes() { return notes; }
    public Double getHeight() { return height; }
    public void setHeight(Double height) { this.height = height; }
    public LocalDate getMembershipEndDate() { return membershipEndDate; }
    public void setMembershipEndDate(LocalDate membershipEndDate) { this.membershipEndDate = membershipEndDate; }
    public boolean isActive() { return active; }
    public AppUser getAccount() { return account; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void updateProfile(
            String fullName,
            String phone,
            String email,
            LocalDate birthDate,
            Gender gender,
            String citizenId,
            String address,
            String avatarUrl,
            String notes) {
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.birthDate = birthDate;
        this.gender = gender;
        this.citizenId = citizenId;
        this.address = address;
        this.avatarUrl = avatarUrl;
        this.notes = notes;
    }

    public void setActive(boolean active) { this.active = active; }
}
