package com.gymmanagement.api.measurement.dto;

import com.gymmanagement.api.measurement.entity.BodyMeasurement;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record BodyMeasurementResponse(
        UUID id,
        Instant measuredAt,
        BigDecimal weightKg,
        BigDecimal bodyFatPercent,
        BigDecimal muscleMassKg,
        BigDecimal bodyWaterPercent,
        BigDecimal proteinPercent,
        String note,
        String trainerName) {

    public static BodyMeasurementResponse from(BodyMeasurement m) {
        return new BodyMeasurementResponse(
                m.getId(),
                m.getMeasuredAt(),
                m.getWeightKg(),
                m.getBodyFatPercent(),
                m.getMuscleMassKg(),
                m.getBodyWaterPercent(),
                m.getProteinPercent(),
                m.getNote(),
                m.getEnteredBy() != null ? m.getEnteredBy().getAccount().getDisplayName() : "Tự nhập");
    }
}
