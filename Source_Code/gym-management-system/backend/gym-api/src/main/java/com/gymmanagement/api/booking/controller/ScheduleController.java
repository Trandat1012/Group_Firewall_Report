package com.gymmanagement.api.booking.controller;

import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleDetailResponse;
import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleResponse;
import com.gymmanagement.api.booking.service.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/schedule")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
public class ScheduleController {

    private final ScheduleService scheduleService;

    public ScheduleController(ScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @GetMapping("/weekly")
    @Operation(summary = "Lịch dạy PT toàn cơ sở theo tuần (Chỉ xem)")
    public ScheduleResponse weekly(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String trainerId,
            @RequestParam(required = false) String status) {
        return scheduleService.weeklySchedule(
                date != null ? date : LocalDate.now(), keyword, trainerId, status);
    }

    @GetMapping("/daily")
    @Operation(summary = "Lịch dạy PT toàn cơ sở theo ngày (Chỉ xem)")
    public ScheduleResponse daily(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String trainerId,
            @RequestParam(required = false) String status) {
        return scheduleService.dailySchedule(
                date != null ? date : LocalDate.now(), keyword, trainerId, status);
    }

    @GetMapping("/range")
    @Operation(summary = "Lọc lịch dạy PT theo khoảng thời gian (Chỉ xem)")
    public ScheduleResponse range(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String trainerId,
            @RequestParam(required = false) String status) {
        return scheduleService.rangeSchedule(fromDate, toDate, keyword, trainerId, status);
    }

    @GetMapping("/{bookingId}")
    @Operation(summary = "Xem chi tiết một lịch PT (Chỉ xem - AD-04)")
    public ScheduleDetailResponse detail(@PathVariable String bookingId) {
        UUID id;
        try {
            id = UUID.fromString(bookingId);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Mã lịch PT không hợp lệ");
        }
        return scheduleService.getBookingDetail(id);
    }
}
