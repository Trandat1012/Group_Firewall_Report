package com.gymmanagement.api.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.GymApiMemberClient.DailyRevenueView;
import com.gymmanagement.api.admin.member.GymApiMemberClient.PackageRevenueView;
import com.gymmanagement.api.admin.member.GymApiMemberClient.PackageView;
import com.gymmanagement.api.admin.member.GymApiMemberClient.RevenueReportView;
import com.gymmanagement.api.admin.security.AdminSecurityConfig;
import com.gymmanagement.api.admin.security.AdminTokenRevocationHandler;
import com.gymmanagement.api.admin.security.GymApiAuthenticationProvider;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import com.gymmanagement.api.admin.security.PortalAccountGuard;
import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.shared.security.JwtService;
import com.gymmanagement.api.shared.security.SecurityConfig;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ReportsManagementController.class,
        excludeFilters = @org.springframework.context.annotation.ComponentScan.Filter(
                type = org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
                classes = com.gymmanagement.api.admin.member.MemberWebConfig.class))
@Import({SecurityConfig.class, AdminSecurityConfig.class, PortalAccountGuard.class})
class ReportsManagementControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean GymApiMemberClient client;
    @MockitoBean AppUserRepository accounts;
    @MockitoBean JwtService jwt;
    @MockitoBean GymApiAuthenticationProvider provider;
    @MockitoBean AdminTokenRevocationHandler logout;

    @Test
    void rendersRevenueReportWithFiltersAndChart() throws Exception {
        UUID packageId = UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 10, 6);
        when(client.getRevenueReport(any(), any(), any(), any())).thenReturn(new RevenueReportView(
                date, date, new BigDecimal("1500000"), 1, new BigDecimal("1500000"), "Premium",
                new BigDecimal("1500000"), List.of(new DailyRevenueView(date, "06/10",
                new BigDecimal("1500000"), 1, 100)), List.of(new PackageRevenueView(packageId.toString(),
                "Premium", new BigDecimal("1500000"), 1, 100))));
        when(client.findPackages(any())).thenReturn(List.of(new PackageView(packageId.toString(), "PREMIUM",
                "Premium", "Gói cao cấp", 30, new BigDecimal("1500000"), 4, "ACTIVE", Instant.now())));

        mvc.perform(get("/admin/reports/revenue").with(authentication(portal())))
                .andExpect(status().isOk())
                .andExpect(view().name("reports/training"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Doanh thu phòng tập")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("revenue-chart")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("1,500,000 VNĐ")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">Lọc</button>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Giá trị trung bình"))));

        mvc.perform(get("/admin/reports/training").with(authentication(portal())))
                .andExpect(status().isOk())
                .andExpect(view().name("reports/training"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Doanh thu phòng tập")));
    }

    private UsernamePasswordAuthenticationToken portal() {
        UUID accountId = UUID.randomUUID();
        var principal = new GymApiPrincipal(accountId.toString(), "Quản trị viên", "0901234567",
                "admin@gym.local", "ADMIN", "token", "refresh");
        when(accounts.findById(accountId)).thenReturn(Optional.of(
                new AppUser("0901234567", "admin@gym.local", "hash", UserRole.ADMIN, false)));
        return new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }
}
