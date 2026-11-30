package com.gymmanagement.api.auth.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.RefreshToken;
import com.gymmanagement.api.auth.dto.AuthUserResponse;
import com.gymmanagement.api.auth.dto.ChangePasswordRequest;
import com.gymmanagement.api.auth.dto.LoginRequest;
import com.gymmanagement.api.auth.dto.ForgotPasswordRequest;
import com.gymmanagement.api.auth.dto.LoginResponse;
import com.gymmanagement.api.auth.dto.LogoutRequest;
import com.gymmanagement.api.auth.dto.RefreshTokenRequest;
import com.gymmanagement.api.auth.dto.RefreshTokenResponse;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.auth.repository.RefreshTokenRepository;
import com.gymmanagement.api.auth.service.email.EmailService;
import com.gymmanagement.api.shared.cache.AdminLookupCache;
import com.gymmanagement.api.shared.security.InvalidTokenException;
import com.gymmanagement.api.shared.security.JwtService;
import io.jsonwebtoken.JwtException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final AppUserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final EmailService emailService;
    private final AdminLookupCache lookupCache;

    public AuthService(AppUserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       TemporaryPasswordGenerator passwordGenerator,
                       EmailService emailService) {
        this(userRepository, refreshTokenRepository, passwordEncoder, jwtService,
                passwordGenerator, emailService, (AdminLookupCache) null);
    }

    @Autowired
    public AuthService(AppUserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       TemporaryPasswordGenerator passwordGenerator,
                       EmailService emailService,
                       ObjectProvider<AdminLookupCache> lookupCacheProvider) {
        this(userRepository, refreshTokenRepository, passwordEncoder, jwtService,
                passwordGenerator, emailService,
                lookupCacheProvider == null ? null : lookupCacheProvider.getIfAvailable());
    }

    private AuthService(AppUserRepository userRepository,
                        RefreshTokenRepository refreshTokenRepository,
                        PasswordEncoder passwordEncoder,
                        JwtService jwtService,
                        TemporaryPasswordGenerator passwordGenerator,
                        EmailService emailService,
                        AdminLookupCache lookupCache) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.passwordGenerator = passwordGenerator;
        this.emailService = emailService;
        this.lookupCache = lookupCache;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        AppUser user = userRepository.findByPhone(request.phone().trim())
                .orElseThrow(() -> new AuthenticationFailedException("Số điện thoại hoặc mật khẩu không đúng"));
        if (!user.isEnabled()) {
            throw new AuthenticationFailedException("Tài khoản đã ngừng hoạt động");
        }
        if (user.isLocked()) {
            throw new AuthenticationFailedException("Tài khoản đã bị khóa");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AuthenticationFailedException("Số điện thoại hoặc mật khẩu không đúng");
        }

        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = jwtService.generateRefreshToken(user);
        persistRefreshToken(user, rawRefreshToken);


        return new LoginResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtService.getAccessExpirationSeconds(),
                user.isMustChangePassword(),
                AuthUserResponse.from(user));
    }

    @Transactional
    public RefreshTokenResponse refresh(RefreshTokenRequest request) {
        try {
            var claims = jwtService.parseAndValidate(request.refreshToken(), JwtService.REFRESH_TOKEN);
            AppUser user = userRepository.findById(jwtService.getUserId(claims))
                    .filter(account -> account.isEnabled() && !account.isLocked())
                    .filter(account -> account.getCredentialVersion() == jwtService.getCredentialVersion(claims))
                    .orElseThrow(() -> new InvalidTokenException("Tài khoản không tồn tại hoặc đã bị khóa"));

            // Validate refresh token against DB and revoke the old one (token rotation)
            String tokenHash = hashToken(request.refreshToken());
            RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                    .orElseThrow(() -> new AuthenticationFailedException("Refresh token không tồn tại"));
            if (!stored.isActiveAt(Instant.now())) {
                throw new AuthenticationFailedException("Refresh token đã bị hủy hoặc hết hạn");
            }
            stored.revoke(Instant.now());

            // Issue new tokens
            String newAccessToken = jwtService.generateAccessToken(user);
            String newRefreshToken = jwtService.generateRefreshToken(user);
            persistRefreshToken(user, newRefreshToken);

            return new RefreshTokenResponse(
                    newAccessToken,
                    newRefreshToken,
                    "Bearer",
                    jwtService.getAccessExpirationSeconds());
        } catch (JwtException | InvalidTokenException exception) {
            throw new AuthenticationFailedException("Refresh token không hợp lệ hoặc đã hết hạn");
        }
    }

    @Transactional
    public void logout(LogoutRequest request) {
        try {
            jwtService.parseAndValidate(request.refreshToken(), JwtService.REFRESH_TOKEN);
            String tokenHash = hashToken(request.refreshToken());
            refreshTokenRepository.findByTokenHash(tokenHash)
                    .ifPresent(token -> token.revoke(Instant.now()));
        } catch (JwtException e) {
            // Token đã hết hạn hoặc không hợp lệ → coi như logout thành công
        }
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        AppUser user = userRepository.findByPhoneAndEmailIgnoreCase(
                        request.phone().trim(), request.email().trim())
                .filter(account -> account.getRole() != com.gymmanagement.api.auth.entity.UserRole.ADMIN)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Số điện thoại hoặc email không khớp với tài khoản"));
        if (!user.isEnabled() || user.isLocked()) {
            throw new IllegalStateException("Tài khoản đang bị khóa hoặc ngừng hoạt động");
        }

        String temporaryPassword = passwordGenerator.generate();
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.invalidateCredentials();
        refreshTokenRepository.deleteByUserId(user.getId());
        if (lookupCache != null) lookupCache.evictAccount(user.getId());
        emailService.sendPasswordReset(
                user.getEmail(), user.getDisplayName(), user.getPhone(), temporaryPassword);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        AppUser user = findEnabledUser(userId);
        if (!user.isMustChangePassword()) {
            if (request.currentPassword() == null
                    || request.currentPassword().isBlank()
                    || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
                throw new IllegalArgumentException("Mật khẩu hiện tại không đúng");
            }
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new IllegalArgumentException("Xác nhận mật khẩu không khớp");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        if (lookupCache != null) lookupCache.evictAccount(user.getId());
    }

    @Transactional(readOnly = true)
    public AuthUserResponse me(UUID userId) {
        return AuthUserResponse.from(findEnabledUser(userId));
    }

    private AppUser findEnabledUser(UUID userId) {
        return userRepository.findById(userId)
                .filter(account -> account.isEnabled() && !account.isLocked())
                .orElseThrow(() -> new AuthenticationFailedException("Tài khoản không tồn tại hoặc đã bị khóa"));
    }

    private void persistRefreshToken(AppUser user, String rawToken) {
        Instant now = Instant.now();
        RefreshToken entity = new RefreshToken(
                user,
                hashToken(rawToken),
                now,
                now.plusMillis(jwtService.getRefreshExpirationMs()),
                null);
        refreshTokenRepository.save(entity);
    }

    static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Hệ thống không hỗ trợ thuật toán mã hóa cần thiết", e);
        }
    }
}
