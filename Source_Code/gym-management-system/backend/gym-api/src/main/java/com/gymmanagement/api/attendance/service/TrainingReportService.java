package com.gymmanagement.api.attendance.service;

import com.gymmanagement.api.attendance.dto.OperationsDtos.DailyTrainingFrequencyItem;
import com.gymmanagement.api.attendance.dto.OperationsDtos.HourlyTrainingFrequencyItem;
import com.gymmanagement.api.attendance.dto.OperationsDtos.MonthlyTrainingReportResponse;
import com.gymmanagement.api.attendance.entity.CheckInRecord;
import com.gymmanagement.api.attendance.repository.CheckInRecordRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrainingReportService {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final CheckInRecordRepository checkInRecordRepository;

    public TrainingReportService(CheckInRecordRepository checkInRecordRepository) {
        this.checkInRecordRepository = checkInRecordRepository;
    }

    @Transactional(readOnly = true)
    public MonthlyTrainingReportResponse monthlyReport(YearMonth month) {
        YearMonth targetMonth = month == null ? YearMonth.now(VIETNAM) : month;
        Instant from = targetMonth.atDay(1).atStartOfDay(VIETNAM).toInstant();
        Instant to = targetMonth.plusMonths(1).atDay(1).atStartOfDay(VIETNAM).toInstant();
        List<CheckInRecord> records = checkInRecordRepository
                .findByCheckInTimeBetweenOrderByCheckInTimeDesc(from, to);

        long[] dailyCounts = new long[targetMonth.lengthOfMonth()];
        long[] hourlyCounts = new long[24];
        Set<java.util.UUID> uniqueMembers = new HashSet<>();
        for (CheckInRecord record : records) {
            var local = record.getCheckInTime().atZone(VIETNAM);
            dailyCounts[local.getDayOfMonth() - 1]++;
            hourlyCounts[local.getHour()]++;
            uniqueMembers.add(record.getMember().getId());
        }

        List<DailyTrainingFrequencyItem> dailyFrequency = new ArrayList<>();
        for (int day = 1; day <= targetMonth.lengthOfMonth(); day++) {
            LocalDate date = targetMonth.atDay(day);
            dailyFrequency.add(new DailyTrainingFrequencyItem(date, String.format("%02d", day), dailyCounts[day - 1]));
        }

        long maxHourly = 0;
        int peakHour = 0;
        for (int hour = 0; hour < hourlyCounts.length; hour++) {
            if (hourlyCounts[hour] > maxHourly) {
                maxHourly = hourlyCounts[hour];
                peakHour = hour;
            }
        }
        List<HourlyTrainingFrequencyItem> hourlyFrequency = new ArrayList<>();
        for (int hour = 5; hour <= 22; hour++) {
            int percentage = maxHourly == 0 ? 0 : (int) Math.round(hourlyCounts[hour] * 100.0 / maxHourly);
            hourlyFrequency.add(new HourlyTrainingFrequencyItem(hourRange(hour), hourlyCounts[hour], percentage));
        }

        double average = uniqueMembers.isEmpty() ? 0 : (double) records.size() / uniqueMembers.size();
        return new MonthlyTrainingReportResponse(targetMonth.atDay(1), records.size(), uniqueMembers.size(),
                Math.round(average * 10.0) / 10.0, hourRange(peakHour), maxHourly, dailyFrequency, hourlyFrequency);
    }

    private String hourRange(int hour) {
        return String.format("%02d:00 - %02d:00", hour, (hour + 1) % 24);
    }
}
