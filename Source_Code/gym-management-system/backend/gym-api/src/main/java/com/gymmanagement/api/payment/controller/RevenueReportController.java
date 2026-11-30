package com.gymmanagement.api.payment.controller;

import com.gymmanagement.api.payment.dto.RevenueReportResponse;
import com.gymmanagement.api.payment.service.RevenueReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
public class RevenueReportController {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final RevenueReportService revenueReportService;

    public RevenueReportController(RevenueReportService revenueReportService) {
        this.revenueReportService = revenueReportService;
    }

    @GetMapping("/revenue")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Báo cáo doanh thu phòng tập theo khoảng thời gian và gói tập")
    public RevenueReportResponse revenue(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) UUID packageId) {
        LocalDate today = LocalDate.now(VIETNAM);
        YearMonth currentMonth = YearMonth.from(today);
        LocalDate effectiveFrom = fromDate == null ? currentMonth.atDay(1) : fromDate;
        LocalDate effectiveTo = toDate == null ? today : toDate;
        return revenueReportService.report(effectiveFrom, effectiveTo, packageId);
    }
}
