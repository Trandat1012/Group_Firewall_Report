package com.gymmanagement.api.admin.trainer;

import com.gymmanagement.api.admin.member.GymApiMemberClient.TrainerPayload;
import com.gymmanagement.api.admin.member.GymApiMemberClient.TrainerView;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public class TrainerForm {
    @NotBlank(message = "Vui lòng nhập họ tên")
    @Size(max = 120, message = "Họ tên không được vượt quá 120 ký tự")
    private String fullName;

    @NotBlank(message = "Vui lòng nhập số điện thoại")
    @Pattern(regexp = "^[0-9+]{9,15}$", message = "Số điện thoại không hợp lệ")
    private String phone;

    @NotBlank(message = "Vui lòng nhập email")
    @Email(message = "Email không hợp lệ")
    private String email;

    @Size(max = 30, message = "Mã nhân viên không được vượt quá 30 ký tự")
    private String employeeCode;

    @NotNull(message = "Vui lòng chọn ngày vào làm")
    @PastOrPresent(message = "Ngày vào làm không thể nằm trong tương lai")
    private LocalDate hireDate;

    @NotBlank(message = "Vui lòng nhập chuyên môn")
    @Size(max = 255, message = "Chuyên môn không được vượt quá 255 ký tự")
    private String specialization;

    @Min(value = 0, message = "Số năm kinh nghiệm không hợp lệ")
    @Max(value = 80, message = "Số năm kinh nghiệm không hợp lệ")
    private int experienceYears;

    @Size(max = 500, message = "Chứng chỉ không được vượt quá 500 ký tự")
    private String certificate;

    @Size(max = 2000, message = "Giới thiệu không được vượt quá 2000 ký tự")
    private String biography;

    private String avatarUrl;

    public TrainerPayload toPayload(String savedAvatarUrl) {
        return new TrainerPayload(fullName, phone, email, employeeCode, hireDate, specialization,
                experienceYears, clean(certificate), clean(biography), clean(savedAvatarUrl));
    }

    public static TrainerForm from(TrainerView trainer) {
        TrainerForm form = new TrainerForm();
        form.setFullName(trainer.fullName());
        form.setPhone(trainer.phone());
        form.setEmail(trainer.email());
        form.setHireDate(trainer.hireDate());
        form.setSpecialization(trainer.specialization());
        form.setExperienceYears(trainer.experienceYears());
        form.setCertificate(trainer.certificate());
        form.setBiography(trainer.biography());
        form.setAvatarUrl(trainer.avatarUrl());
        return form;
    }

    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public LocalDate getHireDate() { return hireDate; }
    public void setHireDate(LocalDate hireDate) { this.hireDate = hireDate; }
    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }
    public int getExperienceYears() { return experienceYears; }
    public void setExperienceYears(int experienceYears) { this.experienceYears = experienceYears; }
    public String getCertificate() { return certificate; }
    public void setCertificate(String certificate) { this.certificate = certificate; }
    public String getBiography() { return biography; }
    public void setBiography(String biography) { this.biography = biography; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
}
