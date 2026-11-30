package com.gymmanagement.api.membership.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record SubmitHoldRequestRequest(
        @NotNull(message = "Ngày bắt đầu bảo lưu không được để trống")
        LocalDate startDate,

        @NotNull(message = "Ngày kết thúc bảo lưu không được để trống")
        LocalDate endDate,

        @NotBlank(message = "Lý do bảo lưu không được để trống")
        String reason
) {}
