package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.security.*;
import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.shared.security.JwtService;
import com.gymmanagement.api.shared.security.SecurityConfig;
import com.gymmanagement.api.staff.controller.ReceptionistController;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.*;
import com.gymmanagement.api.staff.service.ReceptionistService;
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
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {ReceptionistManagementController.class, StaffPasswordController.class, ReceptionistController.class, HomeController.class},
        excludeFilters = @org.springframework.context.annotation.ComponentScan.Filter(
                type = org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
                classes = com.gymmanagement.api.admin.member.MemberWebConfig.class))
@Import({SecurityConfig.class, AdminSecurityConfig.class, PortalAccountGuard.class})
class ReceptionistPortalTest {
    @Autowired MockMvc mvc;
    @MockitoBean GymApiMemberClient client;
    @MockitoBean ReceptionistService service;
    @MockitoBean AppUserRepository accounts;
    @MockitoBean JwtService jwt;
    @MockitoBean GymApiAuthenticationProvider provider;
    @MockitoBean AdminTokenRevocationHandler logout;
    private final UUID profileId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();

    @Test void rendersNewFormWithCsrfAndCreateButton() throws Exception {
        var auth = portal("ADMIN", false);
        var result = mvc.perform(get("/admin/receptionists/new").with(authentication(auth)))
                .andExpect(status().isOk()).andExpect(view().name("receptionists/form")).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("Tạo tài khoản lễ tân", "name=\"_csrf\"", "name=\"employeeCode\"");
    }

    @Test void rendersListAndDetailWithRealTemplates() throws Exception {
        var auth = portal("ADMIN", false);
        when(client.findReceptionists(any(), any(), any(), any(), anyInt()))
                .thenReturn(new ReceptionistPage(List.of(person()), 0, 1, 1, true, true));
        mvc.perform(get("/admin/receptionists").with(authentication(auth)))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("LT-001")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Trang 1 / 1"))));
        when(client.findReceptionist(any(), any())).thenReturn(person());
        mvc.perform(get("/admin/receptionists/" + profileId).with(authentication(auth)))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Cấp lại mật khẩu")));
    }

    @Test void submitsCreateAndRedirectsToCreatedProfile() throws Exception {
        var auth = portal("ADMIN", false);
        when(client.createReceptionist(any(), any())).thenReturn(new AccountOperationResponse(person(), true, "Đã tạo lễ tân"));
        mvc.perform(post("/admin/receptionists").with(authentication(auth)).with(csrf())
                        .param("fullName", "Nguyễn An").param("phone", "0901234567").param("email", "an@example.com")
                        .param("employeeCode", "LT-001").param("hireDate", "2026-01-01"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/receptionists/" + profileId));
        verify(client).createReceptionist(any(), any());
    }

    @Test void preservesFormOnDuplicateAndOnValidationErrors() throws Exception {
        var auth = portal("ADMIN", false);
        when(client.createReceptionist(any(), any())).thenThrow(new MemberClientException("Mã nhân viên đã được sử dụng", null));
        mvc.perform(post("/admin/receptionists").with(authentication(auth)).with(csrf())
                        .param("fullName", "Nguyễn An").param("phone", "0901234567").param("email", "an@example.com")
                        .param("employeeCode", "LT-001").param("hireDate", "2026-01-01"))
                .andExpect(status().isOk()).andExpect(view().name("receptionists/form"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Mã nhân viên đã được sử dụng")));
        mvc.perform(post("/admin/receptionists").with(authentication(auth)).with(csrf()))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("receptionistForm", "fullName", "hireDate", "email"));
    }

    @Test void receptionistCannotManageStaffThroughWebOrApi() throws Exception {
        mvc.perform(get("/admin/receptionists/new").with(authentication(portal("RECEPTIONIST", false))))
                .andExpect(redirectedUrl("/access-denied"));
        mvc.perform(get("/api/v1/receptionists").with(user(accountId.toString()).roles("RECEPTIONIST")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service, client);
    }

    @Test void webMutationsRequireCsrf() throws Exception {
        mvc.perform(post("/admin/receptionists").with(authentication(portal("ADMIN", false))))
                .andExpect(redirectedUrl("/access-denied"));
        verifyNoInteractions(client);
    }

    @Test void receptionistWithTemporaryPasswordIsRedirectedToChangeForm() throws Exception {
        var auth = portal("RECEPTIONIST", true);
        mvc.perform(get("/staff").with(authentication(auth))).andExpect(redirectedUrl("/staff/change-password"));
        var result = mvc.perform(get("/staff/change-password").with(authentication(auth))).andExpect(status().isOk()).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("autocomplete=\"new-password\"", "name=\"_csrf\"");
    }

    @Test void revokedWebSessionIsRejected() throws Exception {
        var auth = portal("ADMIN", false);
        var account = accounts.findById(accountId).orElseThrow();
        account.invalidateCredentials();
        mvc.perform(get("/admin/receptionists/new").with(authentication(auth))).andExpect(redirectedUrl("/login?expired"));
        verifyNoInteractions(client);
    }

    @Test void apiRequiresAdminAndValidInput() throws Exception {
        mvc.perform(post("/api/v1/receptionists").with(user(accountId.toString()).roles("ADMIN"))
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        when(service.findAll(null, null, null, 0, 15)).thenReturn(new ReceptionistPage(List.of(person()), 0, 1, 1, true, true));
        mvc.perform(get("/api/v1/receptionists").with(user(accountId.toString()).roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].employeeCode").value("LT-001"));
    }

    private UsernamePasswordAuthenticationToken portal(String role, boolean temporary) {
        var principal = new GymApiPrincipal(accountId.toString(), "Nguyễn An", "0901234567", "an@example.com", role, "token", "refresh");
        var account = new AppUser("0901234567", "an@example.com", "hash", UserRole.valueOf(role), temporary);
        when(accounts.findById(accountId)).thenReturn(Optional.of(account));
        return new UsernamePasswordAuthenticationToken(principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    private ReceptionistResponse person() {
        return new ReceptionistResponse(profileId, "Nguyễn An", "0901234567", "an@example.com", "LT-001", LocalDate.of(2026, 1, 1), "Sáng", true, false, true, Instant.now(), Instant.now());
    }
}
