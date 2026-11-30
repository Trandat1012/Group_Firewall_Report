package com.gymmanagement.api.auth.repository;

import com.gymmanagement.api.auth.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);
    long deleteByUserId(UUID userId);
    long deleteByExpiresAtBefore(Instant instant);
}
