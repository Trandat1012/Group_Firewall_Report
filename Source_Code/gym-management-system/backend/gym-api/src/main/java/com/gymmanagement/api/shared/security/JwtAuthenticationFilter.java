package com.gymmanagement.api.shared.security;

import com.gymmanagement.api.auth.repository.AppUserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final AppUserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService, AppUserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path != null && (path.equals("/ws") || path.startsWith("/ws/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        try {
            var claims = jwtService.parseAndValidate(header.substring(7), JwtService.ACCESS_TOKEN);
            var user = userRepository.findById(jwtService.getUserId(claims))
                    .filter(account -> account.isEnabled() && !account.isLocked())
                    .filter(account -> account.getCredentialVersion() == jwtService.getCredentialVersion(claims))
                    .orElseThrow(() -> new InvalidTokenException("Tài khoản không tồn tại hoặc đã bị khóa"));
            var authentication = new UsernamePasswordAuthenticationToken(
                    user.getId().toString(), null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            if (user.getRole() == com.gymmanagement.api.auth.entity.UserRole.RECEPTIONIST
                    && user.isMustChangePassword()
                    && !java.util.Set.of("/api/v1/auth/me", "/api/v1/auth/change-password", "/api/v1/auth/logout")
                            .contains(request.getServletPath())) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"code\":\"PASSWORD_CHANGE_REQUIRED\",\"message\":\"Vui lòng đổi mật khẩu tạm trước khi tiếp tục\"}");
                return;
            }
            chain.doFilter(request, response);
        } catch (JwtException | InvalidTokenException exception) {
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":\"INVALID_TOKEN\",\"message\":\"Token không hợp lệ hoặc đã hết hạn\"}");
        }
    }
}
