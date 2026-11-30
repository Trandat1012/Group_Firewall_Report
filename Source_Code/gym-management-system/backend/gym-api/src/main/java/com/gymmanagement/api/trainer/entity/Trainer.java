package com.gymmanagement.api.trainer.entity;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.staff.entity.Staff;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "trainers")
public class Trainer extends Staff {
    @Column(nullable = false, length = 255)
    private String specialization;

    @Column(name = "experience_years", nullable = false)
    private int experienceYears;

    @Column(length = 500)
    private String certificate;

    @Column(columnDefinition = "TEXT")
    private String biography;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    protected Trainer() {
    }

    public Trainer(
            AppUser account,
            String employeeCode,
            LocalDate hireDate,
            String specialization,
            int experienceYears,
            String certificate,
            String biography) {
        super(account, employeeCode, hireDate);
        this.specialization = specialization;
        this.experienceYears = experienceYears;
        this.certificate = certificate;
        this.biography = biography;
    }

    public String getSpecialization() { return specialization; }
    public int getExperienceYears() { return experienceYears; }
    public String getCertificate() { return certificate; }
    public String getBiography() { return biography; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public void updateProfile(String specialization, int experienceYears, String certificate, String biography) {
        this.specialization = specialization;
        this.experienceYears = experienceYears;
        this.certificate = certificate;
        this.biography = biography;
    }
}
