package com.gymmanagement.api.admin.security;

import com.gymmanagement.api.auth.dto.LoginRequest;
import com.gymmanagement.api.auth.dto.LoginResponse;
import com.gymmanagement.api.auth.service.AuthService;
import com.gymmanagement.api.auth.service.AuthenticationFailedException;
import com.gymmanagement.api.shared.security.JwtService;
import java.util.List;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

@Component
public class GymApiAuthenticationProvider implements AuthenticationProvider {
    private static final String ADMIN = "ADMIN";
    private static final String RECEPTIONIST = "RECEPTIONIST";

    private final AuthService authService;
    private final JwtService jwtService;

    public GymApiAuthenticationProvider(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String phone = authentication.getName() == null ? "" : authentication.getName().trim();
        String password = authentication.getCredentials() == null ? "" : authentication.getCredentials().toString();

        LoginResponse response;
        try {
            response = authService.login(new LoginRequest(phone, password));
        } catch (AuthenticationFailedException | IllegalArgumentException exception) {
            String message = exception.getMessage();
            throw new BadCredentialsException(
                    (message == null || message.isBlank()) ? "Số điện thoại hoặc mật khẩu không đúng." : message,
                    exception);
        }

        String role = response.user().role().name();
        if (!ADMIN.equals(role) && !RECEPTIONIST.equals(role)) {
            throw new BadCredentialsException("Tài khoản không có quyền truy cập hệ thống quản trị.");
        }

        GymApiPrincipal principal = new GymApiPrincipal(
                response.user().id().toString(),
                response.user().fullName(),
                response.user().phone(),
                response.user().email(),
                role,
                response.accessToken(),
                response.refreshToken());
        principal.setCredentialVersion(jwtService.getCredentialVersion(
                jwtService.parseAndValidate(response.accessToken(), JwtService.ACCESS_TOKEN)));
        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
