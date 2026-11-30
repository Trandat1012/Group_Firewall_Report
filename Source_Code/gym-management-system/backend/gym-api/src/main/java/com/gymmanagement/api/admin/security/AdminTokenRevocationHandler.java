package com.gymmanagement.api.admin.security;

import com.gymmanagement.api.auth.dto.LogoutRequest;
import com.gymmanagement.api.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.stereotype.Component;

/**
 * Khi admin/staff đăng xuất khỏi web panel, handler này gọi trực tiếp AuthService
 * để thu hồi refresh token trong DB mà không cần đi vòng qua HTTP localhost.
 */
@Component
public class AdminTokenRevocationHandler implements LogoutHandler {
    private static final Logger log = LoggerFactory.getLogger(AdminTokenRevocationHandler.class);

    private final AuthService authService;

    public AdminTokenRevocationHandler(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void logout(HttpServletRequest request,
                       HttpServletResponse response,
                       Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof GymApiPrincipal principal)) {
            return;
        }
        try {
            if (principal.refreshToken() != null && !principal.refreshToken().isBlank()) {
                authService.logout(new LogoutRequest(principal.refreshToken()));
            }
            log.debug("Revoked refresh token for admin user {}", principal.phone());
        } catch (RuntimeException exception) {
            log.warn("Failed to revoke refresh token for admin user {}: {}",
                    principal.phone(), exception.getMessage());
        }
    }
}
