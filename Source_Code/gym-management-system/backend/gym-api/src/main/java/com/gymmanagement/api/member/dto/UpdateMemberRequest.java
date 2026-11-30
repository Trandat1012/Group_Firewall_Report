package com.gymmanagement.api.member.dto;

import com.gymmanagement.api.member.entity.Gender;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record UpdateMemberRequest(
        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 120, message = "Họ tên không được vượt quá 120 ký tự")
        String fullName,

        @NotBlank(message = "Số điện thoại không được để trống")
        @Pattern(regexp = "^[0-9+]{9,15}$", message = "Số điện thoại không hợp lệ")
        String phone,

        @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không hợp lệ")
        @Size(max = 255, message = "Email không được vượt quá 255 ký tự")
        String email,

        @NotNull(message = "Ngày sinh không được để trống")
        @Past(message = "Ngày sinh phải nhỏ hơn ngày hiện tại")
        LocalDate birthDate,

        @NotNull(message = "Giới tính không được để trống")
        Gender gender,

        @Pattern(regexp = "^$|^[0-9]{9,12}$", message = "CCCD không hợp lệ")
        String citizenId,

        @Size(max = 500, message = "Địa chỉ không được vượt quá 500 ký tự")
        String address,

        @Size(max = 500, message = "Đường dẫn ảnh đại diện không hợp lệ")
        String avatarUrl,

        @Size(max = 2000, message = "Ghi chú không được vượt quá 2000 ký tự")
        String notes) {
}
