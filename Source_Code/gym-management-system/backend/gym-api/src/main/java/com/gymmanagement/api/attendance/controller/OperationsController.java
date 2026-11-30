package com.gymmanagement.api.attendance.controller;

import com.gymmanagement.api.attendance.dto.OperationsDtos.LiveCheckInItem;
import com.gymmanagement.api.attendance.dto.OperationsDtos.ManualCheckInRequest;
import com.gymmanagement.api.attendance.dto.OperationsDtos.MonthlyTrainingReportResponse;
import com.gymmanagement.api.attendance.dto.OperationsDtos.OperationsDashboardResponse;
import com.gymmanagement.api.attendance.service.CheckInService;
import com.gymmanagement.api.attendance.service.TrainingReportService;
import com.gymmanagement.api.booking.dto.TrainingHistoryDtos.TrainingHistoryResponse;
import com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewResponse;
import com.gymmanagement.api.booking.entity.BookingStatus;
import com.gymmanagement.api.booking.service.TrainingHistoryService;
import com.gymmanagement.api.booking.service.TrainerReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operations")
public class OperationsController {

    private final CheckInService checkInService;
    private final TrainingHistoryService trainingHistoryService;
    private final TrainingReportService trainingReportService;
    private final TrainerReviewService trainerReviewService;

    public OperationsController(CheckInService checkInService, TrainingHistoryService trainingHistoryService,
            TrainingReportService trainingReportService, TrainerReviewService trainerReviewService) {
        this.checkInService = checkInService;
        this.trainingHistoryService = trainingHistoryService;
        this.trainingReportService = trainingReportService;
        this.trainerReviewService = trainerReviewService;
    }

    @GetMapping("/trainer-reviews")
    @PreAuthorize("hasRole('ADMIN')")
    public TrainerReviewResponse trainerReviews(@RequestParam(required = false) String query,
            @RequestParam(required = false) UUID trainerId, @RequestParam(required = false) Integer rating) {
        return trainerReviewService.findAll(query, trainerId, rating);
    }

    @GetMapping("/trainer-reviews/{reviewId}")
    @PreAuthorize("hasRole('ADMIN')")
    public com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewItem trainerReviewDetail(
            @PathVariable UUID reviewId) {
        return trainerReviewService.findById(reviewId);
    }

    @GetMapping("/training-report")
    @PreAuthorize("hasRole('ADMIN')")
    public MonthlyTrainingReportResponse trainingReport(@RequestParam(required = false) String month) {
        YearMonth selectedMonth = month == null || month.isBlank() ? null : YearMonth.parse(month);
        return trainingReportService.monthlyReport(selectedMonth);
    }

    @GetMapping("/training-history")
    @PreAuthorize("hasRole('ADMIN')")
    public TrainingHistoryResponse trainingHistory(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) UUID trainerId,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        ZoneId vietnam = ZoneId.of("Asia/Ho_Chi_Minh");
        return trainingHistoryService.findAll(query, trainerId, status,
                fromDate == null ? null : fromDate.atStartOfDay(vietnam).toInstant(),
                toDate == null ? null : toDate.plusDays(1).atStartOfDay(vietnam).toInstant());
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Giám sát vận hành - Check-in/Check-out toàn cơ sở thời gian thực")
    public OperationsDashboardResponse dashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String gate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String query) {
        return checkInService.getOperationsDashboard(date, gate, status, query);
    }

    @PostMapping("/check-in")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Nhân viên check-in thủ công tại cửa/khu vực")
    public LiveCheckInItem checkIn(
            @Valid @RequestBody ManualCheckInRequest request,
            Authentication authentication) {
        UUID accountId = null;
        try {
            accountId = UUID.fromString(authentication.getName());
        } catch (Exception ignored) {}
        return checkInService.manualCheckIn(request, accountId);
    }
}
