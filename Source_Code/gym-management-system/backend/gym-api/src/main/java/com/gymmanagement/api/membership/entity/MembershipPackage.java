package com.gymmanagement.api.membership.entity;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "membership_packages")
public class MembershipPackage extends BaseEntity {
    @Column(name = "package_code", nullable = false, unique = true, length = 30)
    private String packageCode;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "duration_days", nullable = false)
    private int durationDays;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "pt_sessions_included", nullable = false)
    private int ptSessionsIncluded;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PackageStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private AppUser createdBy;

    protected MembershipPackage() {
    }

    public MembershipPackage(
            String packageCode,
            String name,
            String description,
            int durationDays,
            BigDecimal price,
            int ptSessionsIncluded,
            AppUser createdBy) {
        this.packageCode = packageCode;
        this.name = name;
        this.description = description;
        this.durationDays = durationDays;
        this.price = price;
        this.ptSessionsIncluded = ptSessionsIncluded;
        this.status = PackageStatus.ACTIVE;
        this.createdBy = createdBy;
    }

    public String getPackageCode() { return packageCode; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getDurationDays() { return durationDays; }
    public BigDecimal getPrice() { return price; }
    public int getPtSessionsIncluded() { return ptSessionsIncluded; }
    public PackageStatus getStatus() { return status; }
    public AppUser getCreatedBy() { return createdBy; }

    public void updateDetails(
            String packageCode,
            String name,
            String description,
            int durationDays,
            BigDecimal price,
            int ptSessionsIncluded) {
        this.packageCode = packageCode;
        this.name = name;
        this.description = description;
        this.durationDays = durationDays;
        this.price = price;
        this.ptSessionsIncluded = ptSessionsIncluded;
    }

    public void setStatus(PackageStatus status) { this.status = status; }
}
