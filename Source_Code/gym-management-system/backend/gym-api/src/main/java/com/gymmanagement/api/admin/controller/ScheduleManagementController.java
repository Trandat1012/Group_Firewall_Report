package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.GymApiMemberClient.ScheduleView;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

@Controller
@RequestMapping("/admin/schedule")
@PreAuthorize("hasRole('ADMIN')")
public class ScheduleManagementController {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;

    private final GymApiMemberClient client;

    public ScheduleManagementController(GymApiMemberClient client) {
        this.client = client;
    }

    @GetMapping
    public String schedule(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "week") String view,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String trainerId,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {

        LocalDate today = LocalDate.now(VIETNAM);
        LocalDate target = date != null ? date : today;
        boolean hasRangeFilter = fromDate != null || toDate != null;
        String effectiveView = hasRangeFilter ? "range"
                : ("day".equalsIgnoreCase(view) ? "day" : "week");

        addAdminShell(model, principal);
        model.addAttribute("view", effectiveView);
        model.addAttribute("today", today);
        model.addAttribute("todayStr", ISO.format(today));
        model.addAttribute("currentDate", target);
        model.addAttribute("currentDateStr", ISO.format(target));
        model.addAttribute("fromDateStr", fromDate != null ? ISO.format(fromDate) : "");
        model.addAttribute("toDateStr", toDate != null ? ISO.format(toDate) : "");
        model.addAttribute("keyword", keyword != null ? keyword.trim() : "");
        model.addAttribute("selectedTrainerId", trainerId != null ? trainerId : "");
        model.addAttribute("selectedStatus", status != null ? status : "");

        // Navigation dates for Week / Day modes
        LocalDate weekStart = target.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        model.addAttribute("prevWeek", ISO.format(weekStart.minusWeeks(1)));
        model.addAttribute("nextWeek", ISO.format(weekStart.plusWeeks(1)));
        model.addAttribute("prevDay",  ISO.format(target.minusDays(1)));
        model.addAttribute("nextDay",  ISO.format(target.plusDays(1)));

        model.addAttribute("currentScheduleUrl", buildCurrentUrl(
                effectiveView, target, fromDate, toDate, keyword, trainerId, status));

        try {
            model.addAttribute("trainers", client.findTrainerOptions(principal));
            ScheduleView schedule = switch (effectiveView) {
                case "range" -> client.rangeSchedule(
                        principal,
                        fromDate != null ? ISO.format(fromDate) : null,
                        toDate != null ? ISO.format(toDate) : null,
                        keyword, trainerId, status);
                case "day" -> client.dailySchedule(
                        principal, ISO.format(target), keyword, trainerId, status);
                default -> client.weeklySchedule(
                        principal, ISO.format(target), keyword, trainerId, status);
            };
            model.addAttribute("schedule", schedule);
        } catch (MemberClientException e) {
            model.addAttribute("errorMessage", e.getMessage());
        }

        return "schedule/index";
    }

    @GetMapping("/{bookingId}")
    public String detail(
            @PathVariable String bookingId,
            @RequestParam(required = false) String back,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {
        addAdminShell(model, principal);
        model.addAttribute("backUrl", sanitizeBackUrl(back));
        try {
            model.addAttribute("detail", client.getScheduleDetail(principal, bookingId));
        } catch (MemberClientException e) {
            model.addAttribute("errorMessage", e.getMessage());
        }
        return "schedule/detail";
    }

    private String buildCurrentUrl(
            String view, LocalDate date, LocalDate fromDate, LocalDate toDate,
            String keyword, String trainerId, String status) {
        var builder = UriComponentsBuilder.fromPath("/admin/schedule")
                .queryParam("view", view);
        if ("range".equals(view)) {
            if (fromDate != null) builder.queryParam("fromDate", ISO.format(fromDate));
            if (toDate != null) builder.queryParam("toDate", ISO.format(toDate));
        } else if (date != null) {
            builder.queryParam("date", ISO.format(date));
        }
        if (keyword != null && !keyword.isBlank()) builder.queryParam("keyword", keyword.trim());
        if (trainerId != null && !trainerId.isBlank()) builder.queryParam("trainerId", trainerId.trim());
        if (status != null && !status.isBlank()) builder.queryParam("status", status.trim());
        return builder.build().toUriString();
    }

    private String sanitizeBackUrl(String back) {
        if (back != null && back.startsWith("/admin/schedule") && !back.startsWith("//")) {
            return back;
        }
        return "/admin/schedule";
    }

    private void addAdminShell(Model model, GymApiPrincipal principal) {
        model.addAttribute("portal", "admin");
        model.addAttribute("basePath", "/admin");
        model.addAttribute("isAdmin", true);
        model.addAttribute("roleName", "Quản trị viên");
        model.addAttribute("phone", principal.phone());
        model.addAttribute("fullName", principal.fullName());
    }
}
