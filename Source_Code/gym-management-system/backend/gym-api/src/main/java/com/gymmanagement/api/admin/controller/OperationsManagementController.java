package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.GymApiMemberClient.ManualCheckInPayload;
import com.gymmanagement.api.admin.member.GymApiMemberClient.OperationsDashboardView;
import com.gymmanagement.api.admin.member.GymApiMemberClient.TrainingHistoryView;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/{portal:admin|staff}/operations")
public class OperationsManagementController {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;

    private final GymApiMemberClient client;

    public OperationsManagementController(GymApiMemberClient client) {
        this.client = client;
    }

    @GetMapping
    public String index(
            @PathVariable String portal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String query,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {

        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        LocalDate target = (date != null) ? date : today;
        String targetDateStr = ISO.format(target);

        addShell(model, portal, principal);
        model.addAttribute("today", today);
        model.addAttribute("todayStr", ISO.format(today));
        model.addAttribute("currentDate", target);
        model.addAttribute("currentDateStr", targetDateStr);
        model.addAttribute("selectedStatus", (status != null) ? status : "");
        model.addAttribute("query", (query != null) ? query : "");

        try {
            OperationsDashboardView dashboard = client.getOperationsDashboard(
                    principal, targetDateStr, null, status, query);
            model.addAttribute("dashboard", dashboard);
            model.addAttribute("stats", dashboard.stats());
            model.addAttribute("gateTraffic", dashboard.gateTraffic());
            model.addAttribute("hourlyTraffic", dashboard.hourlyTraffic());
            model.addAttribute("logs", dashboard.logs());
        } catch (MemberClientException e) {
            model.addAttribute("errorMessage", e.getMessage());
        }

        return "operations/index";
    }

    @GetMapping("/live-data")
    @ResponseBody
    public OperationsDashboardView liveData(
            @PathVariable String portal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String query,
            @AuthenticationPrincipal GymApiPrincipal principal) {
        LocalDate target = (date != null) ? date : LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        return client.getOperationsDashboard(principal, ISO.format(target), null, status, query);
    }

    @GetMapping("/training-history")
    @PreAuthorize("hasRole('ADMIN')")
    public String trainingHistory(
            @PathVariable String portal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String trainerId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {
        addShell(model, portal, principal);
        model.addAttribute("query", query == null ? "" : query);
        model.addAttribute("selectedTrainerId", trainerId == null ? "" : trainerId);
        model.addAttribute("selectedStatus", status == null ? "" : status);
        model.addAttribute("fromDate", fromDate == null ? "" : ISO.format(fromDate));
        model.addAttribute("toDate", toDate == null ? "" : ISO.format(toDate));
        try {
            model.addAttribute("trainers", client.findTrainerOptions(principal));
            TrainingHistoryView history = client.getTrainingHistory(principal, query, trainerId, status,
                    fromDate == null ? null : ISO.format(fromDate),
                    toDate == null ? null : ISO.format(toDate));
            model.addAttribute("history", history);
            model.addAttribute("stats", history.stats());
        } catch (MemberClientException e) {
            model.addAttribute("errorMessage", e.getMessage());
        }
        return "operations/training-history";
    }

    @PostMapping("/check-in")
    public String manualCheckIn(
            @PathVariable String portal,
            @RequestParam String memberIdentifier,
            @RequestParam(required = false) String gate,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) String manualReason,
            @RequestParam(required = false) String redirectDate,
            @RequestParam(required = false) String redirectStatus,
            @RequestParam(required = false) String redirectQuery,
            @AuthenticationPrincipal GymApiPrincipal principal,
            RedirectAttributes redirectAttributes) {
        try {
            ManualCheckInPayload payload = new ManualCheckInPayload(
                    memberIdentifier, gate, area, manualReason);
            client.manualCheckIn(principal, payload);
            redirectAttributes.addFlashAttribute("successMessage", "Ghi nhận check-in thành công cho hội viên!");
        } catch (MemberClientException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }

        return buildRedirectUrl(portal, redirectDate, redirectStatus, redirectQuery);
    }

    private String buildRedirectUrl(String portal, String date, String status, String query) {
        StringBuilder sb = new StringBuilder("redirect:/").append(portal).append("/operations");
        boolean hasParam = false;
        if (date != null && !date.isBlank()) {
            sb.append("?date=").append(date);
            hasParam = true;
        }
        if (status != null && !status.isBlank()) {
            sb.append(hasParam ? "&" : "?").append("status=").append(status);
            hasParam = true;
        }
        if (query != null && !query.isBlank()) {
            sb.append(hasParam ? "&" : "?").append("query=").append(query);
        }
        return sb.toString();
    }

    private void addShell(Model model, String portal, GymApiPrincipal principal) {
        boolean isAdmin = "ADMIN".equals(principal.role());
        model.addAttribute("portal", portal);
        model.addAttribute("basePath", "/" + portal);
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("roleName", isAdmin ? "Quản trị viên" : "Nhân viên lễ tân");
        model.addAttribute("phone", principal.phone());
        model.addAttribute("fullName", principal.fullName());
    }
}
