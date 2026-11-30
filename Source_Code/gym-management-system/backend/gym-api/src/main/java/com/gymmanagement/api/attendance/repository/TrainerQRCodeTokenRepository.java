package com.gymmanagement.api.attendance.repository;

import com.gymmanagement.api.attendance.entity.QRCodeStatus;
import com.gymmanagement.api.attendance.entity.TrainerQRCodeToken;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainerQRCodeTokenRepository extends JpaRepository<TrainerQRCodeToken, UUID> {
    Optional<TrainerQRCodeToken> findByTokenHash(String tokenHash);
    List<TrainerQRCodeToken> findByTrainerIdAndStatus(UUID trainerId, QRCodeStatus status);
}
