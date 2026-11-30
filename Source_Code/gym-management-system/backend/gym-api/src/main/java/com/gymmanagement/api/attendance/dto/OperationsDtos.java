package com.gymmanagement.api.attendance.dto;

import com.gymmanagement.api.attendance.entity.CheckInMethod;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class OperationsDtos {

    public record HourlyTrafficItem(
            String timeSlot,
            long checkIns,
            long checkOuts
    ) {}

    public record GateTrafficItem(
            String gateName,
            String areaName,
            long currentInside,
            long totalToday,
            int percentage
    ) {}

    public record OperationalStatsResponse(
            long currentlyInGym,
            long todayCheckIns,
            long todayCheckOuts,
            int capacityLimit,
            int occupancyPercent,
            String occupancyStatus,
            String occupancyStatusCss,
            String peakHourRange,
            long peakHourCount
    ) {}

    public record LiveCheckInItem(
            UUID id,
            UUID memberId,
            String personRole,
            String memberCode,
            String memberName,
            String memberPhone,
            String memberAvatarUrl,
            String packageName,
            String gate,
            String area,
            Instant checkInTime,
            Instant checkOutTime,
            String durationText,
            CheckInMethod method,
            boolean isInside,
            String statusLabel,
            String statusCss,
            String manualReason,
            String performedByName
    ) {}

    public record OperationsDashboardResponse(
            LocalDate date,
            OperationalStatsResponse stats,
            List<GateTrafficItem> gateTraffic,
            List<HourlyTrafficItem> hourlyTraffic,
            List<LiveCheckInItem> logs,
            Instant timestamp
    ) {}

    public record ManualCheckInRequest(
            String memberIdentifier,
            String gate,
            String area,
            String manualReason
    ) {}

    public record DailyTrainingFrequencyItem(LocalDate date, String label, long checkIns) {}

    public record HourlyTrainingFrequencyItem(String timeSlot, long checkIns, int percentage) {}

    public record MonthlyTrainingReportResponse(
            LocalDate monthStart,
            long totalCheckIns,
            long activeMembers,
            double averageVisitsPerMember,
            String peakHourRange,
            long peakHourCheckIns,
            List<DailyTrainingFrequencyItem> dailyFrequency,
            List<HourlyTrainingFrequencyItem> hourlyFrequency) {}
}
