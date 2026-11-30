package com.gymmanagement.api.membership.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record MembershipPackageRequest(
        @NotBlank(message = "Mã gói không được để trống")
        @Size(max = 30, message = "Mã gói tối đa 30 ký tự")
        String packageCode,

        @NotBlank(message = "Tên gói không được để trống")
        @Size(max = 150, message = "Tên gói tối đa 150 ký tự")
        String name,

        @NotBlank(message = "Mô tả không được để trống")
        String description,

        @Min(value = 1, message = "Số ngày phải lớn hơn 0")
        int durationDays,

        @NotNull(message = "Giá không được để trống")
        @Min(value = 0, message = "Giá phải lớn hơn hoặc bằng 0")
        BigDecimal price,

        @Min(value = 0, message = "Số buổi PT phải lớn hơn hoặc bằng 0")
        int ptSessionsIncluded) {
}
