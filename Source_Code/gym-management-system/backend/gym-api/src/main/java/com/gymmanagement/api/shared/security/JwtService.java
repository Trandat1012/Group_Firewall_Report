package com.gymmanagement.api.shared.security;

import com.gymmanagement.api.auth.entity.AppUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    public static final String ACCESS_TOKEN = "access";
    public static final String REFRESH_TOKEN = "refresh";

    private final SecretKey signingKey;
    private final long accessExpirationMs;
    private final long refreshExpirationMs;

    public JwtService(
            @Value("${auth.jwt.secret}") String secret,
            @Value("${auth.jwt.access-expiration-ms}") long accessExpirationMs,
            @Value("${auth.jwt.refresh-expiration-ms}") long refreshExpirationMs) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessExpirationMs = accessExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    public String generateAccessToken(AppUser user) {
        return generate(user, ACCESS_TOKEN, accessExpirationMs);
    }

    public String generateRefreshToken(AppUser user) {
        return generate(user, REFRESH_TOKEN, refreshExpirationMs);
    }

    public Claims parseAndValidate(String token, String expectedType) {
        Claims claims = Jwts.parser().verifyWith(signingKey).build()
                .parseSignedClaims(token).getPayload();
        if (!expectedType.equals(claims.get("tokenType", String.class))) {
            throw new InvalidTokenException("Loại token không hợp lệ");
        }
        return claims;
    }

    public UUID getUserId(Claims claims) {
        try {
            return UUID.fromString(claims.getSubject());
        } catch (IllegalArgumentException exception) {
            throw new InvalidTokenException("Token không chứa người dùng hợp lệ", exception);
        }
    }

    public long getAccessExpirationSeconds() {
        return accessExpirationMs / 1000;
    }

    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    public long getCredentialVersion(Claims claims) {
        Number version = claims.get("credentialVersion", Number.class);
        return version == null ? 0 : version.longValue();
    }

    private String generate(AppUser user, String tokenType, long expirationMs) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim("phone", user.getPhone())
                .claim("role", user.getRole().name())
                .claim("tokenType", tokenType)
                .claim("credentialVersion", user.getCredentialVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(signingKey)
                .compact();
    }
}
