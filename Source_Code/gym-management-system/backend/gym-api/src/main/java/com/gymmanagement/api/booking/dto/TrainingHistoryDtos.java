package com.gymmanagement.api.booking.dto;

import java.time.Instant;
import java.util.List;

/** DTOs used by the administrator's PT session monitoring screen. */
public final class TrainingHistoryDtos {
    private TrainingHistoryDtos() {
    }

    public record TrainingSessionHistoryItem(
            String bookingId,
            Instant scheduledStartAt,
            Instant scheduledEndAt,
            String memberId,
            String memberName,
            String memberPhone,
            String memberAvatarUrl,
            String trainerId,
            String trainerName,
            String trainerAvatarUrl,
            String packageName,
            int remainingPtSessions,
            String status,
            String statusLabel,
            String statusCss,
            Instant confirmedAt,
            Instant completedAt,
            String note) {
    }

    public record TrainingHistoryStats(
            long total,
            long confirmed,
            long completed,
            long cancelledOrRejected) {
    }

    public record TrainingHistoryResponse(
            List<TrainingSessionHistoryItem> sessions,
            TrainingHistoryStats stats) {
    }
}
