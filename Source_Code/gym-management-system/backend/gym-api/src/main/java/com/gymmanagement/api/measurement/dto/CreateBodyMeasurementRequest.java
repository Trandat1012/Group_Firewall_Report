package com.gymmanagement.api.measurement.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CreateBodyMeasurementRequest(
        @NotNull(message = "Cân nặng không được để trống")
        @DecimalMin(value = "0.0", inclusive = false, message = "Cân nặng phải lớn hơn 0")
        BigDecimal weightKg,

        @NotNull(message = "Tỉ lệ mỡ không được để trống")
        @DecimalMin(value = "0.0", message = "Tỉ lệ mỡ không được âm")
        @DecimalMax(value = "100.0", message = "Tỉ lệ mỡ không được vượt quá 100")
        BigDecimal bodyFatPercent,

        @NotNull(message = "Lượng cơ không được để trống")
        @DecimalMin(value = "0.0", message = "Lượng cơ không được âm")
        BigDecimal muscleMassKg,

        @NotNull(message = "Tỉ lệ nước không được để trống")
        @DecimalMin(value = "0.0", message = "Tỉ lệ nước không được âm")
        @DecimalMax(value = "100.0", message = "Tỉ lệ nước không được vượt quá 100")
        BigDecimal bodyWaterPercent,

        @NotNull(message = "Tỉ lệ protein không được để trống")
        @DecimalMin(value = "0.0", message = "Tỉ lệ protein không được âm")
        @DecimalMax(value = "100.0", message = "Tỉ lệ protein không được vượt quá 100")
        BigDecimal proteinPercent,

        String note
) {
}
