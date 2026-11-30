package com.gymmanagement.api.attendance.repository;

import com.gymmanagement.api.attendance.entity.QRCodeStatus;
import com.gymmanagement.api.attendance.entity.QRCodeToken;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QRCodeTokenRepository extends JpaRepository<QRCodeToken, UUID> {
    Optional<QRCodeToken> findByTokenHash(String tokenHash);
    List<QRCodeToken> findByMemberIdAndStatus(UUID memberId, QRCodeStatus status);
    long deleteByExpiresAtBefore(Instant instant);
}
