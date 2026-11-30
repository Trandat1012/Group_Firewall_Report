package com.gymmanagement.api.attendance.dto;

import com.gymmanagement.api.attendance.entity.CheckInMethod;
import com.gymmanagement.api.attendance.entity.CheckInRecord;
import java.time.Instant;
import java.util.UUID;

public record CheckInRecordResponse(
        UUID id,
        Instant checkInTime,
        Instant checkOutTime,
        CheckInMethod method,
        String manualReason,
        String packageName) {

    public static CheckInRecordResponse from(CheckInRecord record) {
        return new CheckInRecordResponse(
                record.getId(),
                record.getCheckInTime(),
                record.getCheckOutTime(),
                record.getMethod(),
                record.getManualReason(),
                record.getSubscription().getMembershipPackage().getName());
    }
}
