package com.gymmanagement.api.admin.receptionist;

import com.gymmanagement.api.staff.dto.ReceptionistDtos.ProfileRequest;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.ReceptionistResponse;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public class ReceptionistForm {
    @NotBlank(message = "Vui lòng nhập họ tên") @Size(max = 120, message = "Họ tên không được vượt quá 120 ký tự")
    private String fullName;
    @NotBlank(message = "Vui lòng nhập số điện thoại")
    @Pattern(regexp = "^[0-9+]{9,15}$", message = "Số điện thoại không hợp lệ")
    private String phone;
    @NotBlank(message = "Vui lòng nhập email") @Email(message = "Email không hợp lệ") @Size(max = 255, message = "Email không được vượt quá 255 ký tự")
    private String email;
    @Size(max = 30, message = "Mã nhân viên không được vượt quá 30 ký tự")
    private String employeeCode;
    @NotNull(message = "Vui lòng chọn ngày vào làm")
    @PastOrPresent(message = "Ngày vào làm không thể nằm trong tương lai")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate hireDate;
    public ProfileRequest toPayload() { return new ProfileRequest(fullName, phone, email, employeeCode, hireDate, null); }
    public static ReceptionistForm from(ReceptionistResponse response) {
        ReceptionistForm form = new ReceptionistForm();
        form.setFullName(response.fullName()); form.setPhone(response.phone()); form.setEmail(response.email());
        form.setHireDate(response.hireDate());
        return form;
    }
    public String getFullName() { return fullName; }
    public void setFullName(String value) { fullName = value; }
    public String getPhone() { return phone; }
    public void setPhone(String value) { phone = value; }
    public String getEmail() { return email; }
    public void setEmail(String value) { email = value; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String value) { employeeCode = value; }
    public LocalDate getHireDate() { return hireDate; }
    public void setHireDate(LocalDate value) { hireDate = value; }
}
