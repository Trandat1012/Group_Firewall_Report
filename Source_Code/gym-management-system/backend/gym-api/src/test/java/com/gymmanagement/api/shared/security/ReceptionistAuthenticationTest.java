package com.gymmanagement.api.shared.security;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReceptionistAuthenticationTest {
    private final JwtService jwt = new JwtService("test-secret-long-enough-for-hmac-sha256-123456789", 60000, 120000);
    private final AppUserRepository accounts = mock(AppUserRepository.class);

    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test
    void resetRejectsPreviouslyIssuedAccessTokenEvenWithEnabledAccount() throws Exception {
        AppUser account = account(false);
        String oldToken = jwt.generateAccessToken(account);
        account.invalidateCredentials();
        assertThat(call(account, oldToken, "/api/v1/auth/change-password").getStatus()).isEqualTo(401);
    }

    @Test
    void disabledAccountCannotUseExistingToken() throws Exception {
        AppUser account = account(false);
        String token = jwt.generateAccessToken(account);
        account.setEnabled(false);
        assertThat(call(account, token, "/api/v1/auth/me").getStatus()).isEqualTo(401);
    }

    @Test
    void temporaryPasswordBlocksBusinessApiButAllowsPasswordChange() throws Exception {
        AppUser account = account(true);
        String token = jwt.generateAccessToken(account);
        assertThat(call(account, token, "/api/v1/members").getStatus()).isEqualTo(403);
        assertThat(call(account, token, "/api/v1/auth/change-password").getStatus()).isEqualTo(200);
    }

    @Test
    void newCredentialVersionCanAuthenticate() throws Exception {
        AppUser account = account(false);
        account.invalidateCredentials();
        assertThat(call(account, jwt.generateAccessToken(account), "/api/v1/auth/me").getStatus()).isEqualTo(200);
    }

    private AppUser account(boolean temporary) {
        var account = new AppUser("0901234567", "receptionist@example.com", "hash", UserRole.RECEPTIONIST, temporary);
        ReflectionTestUtils.setField(account, "id", UUID.randomUUID());
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));
        return account;
    }

    private MockHttpServletResponse call(AppUser account, String token, String path) throws Exception {
        var request = new MockHttpServletRequest("POST", path);
        request.setServletPath(path);
        request.addHeader("Authorization", "Bearer " + token);
        var response = new MockHttpServletResponse();
        new JwtAuthenticationFilter(jwt, accounts).doFilter(request, response, (req, res) -> {
            assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo(account.getId().toString());
        });
        return response;
    }
}
