package com.gymmanagement.api.admin.member;

import com.gymmanagement.api.admin.member.GymApiMemberClient.MemberPayload;
import com.gymmanagement.api.admin.member.GymApiMemberClient.MemberView;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public class MemberForm {
    @NotBlank(message = "Vui lòng nhập họ tên")
    @Size(max = 120, message = "Họ tên không được vượt quá 120 ký tự")
    private String fullName;

    @NotBlank(message = "Vui lòng nhập số điện thoại")
    @Pattern(regexp = "^[0-9+]{9,15}$", message = "Số điện thoại không hợp lệ")
    private String phone;

    @NotBlank(message = "Vui lòng nhập email")
    @Email(message = "Email không hợp lệ")
    private String email;

    @NotNull(message = "Vui lòng chọn ngày sinh")
    @Past(message = "Ngày sinh phải nhỏ hơn ngày hiện tại")
    private LocalDate birthDate;

    @NotBlank(message = "Vui lòng chọn giới tính")
    @Pattern(regexp = "MALE|FEMALE|OTHER", message = "Giới tính không hợp lệ")
    private String gender;

    @Pattern(regexp = "^$|^[0-9]{9,12}$", message = "CCCD không hợp lệ")
    private String citizenId;

    @Size(max = 500, message = "Địa chỉ không được vượt quá 500 ký tự")
    private String address;

    private String avatarUrl;

    @Size(max = 2000, message = "Ghi chú không được vượt quá 2000 ký tự")
    private String notes;

    public static MemberForm from(MemberView member) {
        MemberForm form = new MemberForm();
        form.fullName = member.fullName();
        form.phone = member.phone();
        form.email = member.email();
        form.birthDate = member.birthDate();
        form.gender = member.gender();
        form.citizenId = member.citizenId();
        form.address = member.address();
        form.avatarUrl = member.avatarUrl();
        form.notes = member.notes();
        return form;
    }

    public MemberPayload toPayload(String savedAvatarUrl) {
        return new MemberPayload(
                fullName, phone, email, birthDate, gender,
                blankToNull(citizenId), blankToNull(address), blankToNull(savedAvatarUrl),
                blankToNull(notes));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getCitizenId() { return citizenId; }
    public void setCitizenId(String citizenId) { this.citizenId = citizenId; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
