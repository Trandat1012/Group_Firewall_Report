package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.GymApiMemberClient.RevenueReportView;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.YearMonth;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/reports")
public class ReportsManagementController {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final GymApiMemberClient client;

    public ReportsManagementController(GymApiMemberClient client) {
        this.client = client;
    }

    @GetMapping({"/revenue", "/training"})
    public String revenueReport(
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String packageId,
            @AuthenticationPrincipal GymApiPrincipal principal, Model model) {
        LocalDate today = LocalDate.now(VIETNAM);
        String selectedFrom = fromDate == null || fromDate.isBlank()
                ? YearMonth.from(today).atDay(1).toString() : fromDate;
        String selectedTo = toDate == null || toDate.isBlank() ? today.toString() : toDate;
        model.addAttribute("portal", "admin");
        model.addAttribute("basePath", "/admin");
        model.addAttribute("isAdmin", true);
        model.addAttribute("roleName", "Quản trị viên");
        model.addAttribute("phone", principal.phone());
        model.addAttribute("fullName", principal.fullName());
        model.addAttribute("selectedFromDate", selectedFrom);
        model.addAttribute("selectedToDate", selectedTo);
        model.addAttribute("selectedPackageId", packageId == null ? "" : packageId);
        try {
            LocalDate.parse(selectedFrom);
            LocalDate.parse(selectedTo);
            RevenueReportView report = client.getRevenueReport(principal, selectedFrom, selectedTo, packageId);
            model.addAttribute("report", report);
            model.addAttribute("packages", client.findPackages(principal));
        } catch (MemberClientException | IllegalArgumentException exception) {
            model.addAttribute("errorMessage", exception instanceof MemberClientException
                    ? exception.getMessage() : "Khoảng thời gian báo cáo không hợp lệ.");
            try {
                model.addAttribute("packages", client.findPackages(principal));
            } catch (MemberClientException ignored) {
                model.addAttribute("packages", java.util.List.of());
            }
        }
        return "reports/training";
    }
}
