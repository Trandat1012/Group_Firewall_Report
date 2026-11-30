package com.gymmanagement.api.booking.dto;

import com.gymmanagement.api.booking.entity.BookingStatus;
import java.time.Instant;
import java.util.UUID;

public record ScheduleBookingRow(
        UUID bookingId,
        Instant scheduledStartAt,
        Instant scheduledEndAt,
        BookingStatus status,
        UUID memberId,
        String memberFullName,
        String memberPhone,
        String memberAvatarUrl,
        UUID trainerId,
        String trainerEmployeeCode,
        String trainerAvatarUrl,
        String trainerDisplayName) {
}
