package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.GymApiMemberClient.ScheduleDetailView;
import com.gymmanagement.api.admin.member.GymApiMemberClient.ScheduleView;
import com.gymmanagement.api.admin.security.*;
import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.booking.controller.ScheduleController;
import com.gymmanagement.api.booking.service.ScheduleService;
import com.gymmanagement.api.shared.exception.GlobalExceptionHandler;
import com.gymmanagement.api.shared.security.JwtService;
import com.gymmanagement.api.shared.security.SecurityConfig;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(
        controllers = {ScheduleManagementController.class, ScheduleController.class},
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = com.gymmanagement.api.admin.member.MemberWebConfig.class))
@Import({SecurityConfig.class, AdminSecurityConfig.class, PortalAccountGuard.class, GlobalExceptionHandler.class})
class ScheduleManagementTest {

    @Autowired MockMvc mvc;
    @MockitoBean GymApiMemberClient client;
    @MockitoBean ScheduleService scheduleService;
    @MockitoBean AppUserRepository accounts;
    @MockitoBean JwtService jwt;
    @MockitoBean GymApiAuthenticationProvider provider;
    @MockitoBean AdminTokenRevocationHandler logout;

    private final UUID accountId = UUID.randomUUID();
    private final UUID bookingId = UUID.fromString("a1b2c3d4-1111-2222-3333-444455556666");

    @Test
    void adminCanFilterScheduleByKeywordAndDateRange() throws Exception {
        var auth = portal("ADMIN");
        when(client.findTrainerOptions(any())).thenReturn(List.of());
        when(client.rangeSchedule(any(), eq("2026-11-01"), eq("2026-11-30"), eq("PT-001"), any(), any()))
                .thenReturn(new ScheduleView(
                        LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                        List.of(), List.of(), 0, 0, 0, 0));

        mvc.perform(get("/admin/schedule")
                        .with(authentication(auth))
                        .param("fromDate", "2026-11-01")
                        .param("toDate", "2026-11-30")
                        .param("keyword", "PT-001"))
                .andExpect(status().isOk())
                .andExpect(view().name("schedule/index"))
                .andExpect(model().attribute("view", "range"));

        verify(client).rangeSchedule(any(), eq("2026-11-01"), eq("2026-11-30"), eq("PT-001"), any(), any());
    }

    @Test
    void adminCanViewAll13DetailFieldsAndReturnToListSafely() throws Exception {
        var auth = portal("ADMIN");
        when(client.getScheduleDetail(any(), eq(bookingId.toString()))).thenReturn(new ScheduleDetailView(
                bookingId.toString(), "PTB-A1B2C3D4",
                UUID.randomUUID().toString(), "Lê Hội Viên", "MEM-123456789ABC", "0909000111", null,
                UUID.randomUUID().toString(), "Trần Huấn Luyện", "PT-88889999", "0909000222", null,
                LocalDate.of(2026, 11, 28), LocalTime.of(8, 0), LocalTime.of(9, 0),
                "CANCELLED_BY_MEMBER", "HV hủy", "status-inactive",
                LocalDateTime.of(2026, 11, 25, 10, 15),
                LocalDateTime.of(2026, 11, 25, 11, 0),
                LocalDateTime.of(2026, 11, 27, 19, 30),
                "Bận công tác đột xuất", false));

        String html = mvc.perform(get("/admin/schedule/" + bookingId)
                        .with(authentication(auth))
                        .param("back", "/admin/schedule?view=week&keyword=PT-8888"))
                .andExpect(status().isOk())
                .andExpect(view().name("schedule/detail"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains(
                "PTB-A1B2C3D4",
                "Lê Hội Viên", "MEM-123456789ABC",
                "Trần Huấn Luyện", "PT-88889999",
                "28/11/2026", "08:00", "09:00",
                "HV hủy",
                "25/11/2026 10:15", "25/11/2026 11:00", "27/11/2026 19:30",
                "Bận công tác đột xuất",
                "/admin/schedule?view=week&amp;keyword=PT-8888");
        assertThat(html).doesNotContain("method=\"post\"");

        // Reject external open-redirect back URLs
        mvc.perform(get("/admin/schedule/" + bookingId)
                        .with(authentication(auth))
                        .param("back", "https://evil.example.com"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("backUrl", "/admin/schedule"));
    }

    @Test
    void invalidBookingUuidReturnsBadRequestOnApi() throws Exception {
        mvc.perform(get("/api/v1/schedule/not-a-uuid").with(user(accountId.toString()).roles("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Mã lịch PT không hợp lệ"));
    }

    @Test
    void nonAdminRolesAreBlockedAndNoMutationAllowed() throws Exception {
        mvc.perform(get("/admin/schedule").with(authentication(portal("RECEPTIONIST"))))
                .andExpect(redirectedUrl("/access-denied"));

        mvc.perform(get("/api/v1/schedule/weekly").with(user(accountId.toString()).roles("RECEPTIONIST")))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/schedule/" + bookingId).with(user(accountId.toString()).roles("MEMBER")))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/schedule").with(user(accountId.toString()).roles("ADMIN")))
                .andExpect(status().is4xxClientError());
        mvc.perform(delete("/api/v1/schedule/" + bookingId).with(user(accountId.toString()).roles("ADMIN")))
                .andExpect(status().is4xxClientError());
    }

    private UsernamePasswordAuthenticationToken portal(String role) {
        var principal = new GymApiPrincipal(
                accountId.toString(), "Admin Test", "0900000001", "admin@pulsefit.vn", role, "token", "refresh");
        var account = new AppUser("0900000001", "admin@pulsefit.vn", "hash", UserRole.valueOf(role), false);
        when(accounts.findById(accountId)).thenReturn(Optional.of(account));
        return new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}
