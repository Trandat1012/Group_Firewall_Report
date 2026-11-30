package com.gymmanagement.api.booking.dto;

import java.time.Instant;
import java.util.List;

public final class TrainerReviewDtos {
    private TrainerReviewDtos() {}

    public record TrainerReviewItem(String id, String trainerId, String trainerName, String trainerAvatarUrl,
            String memberName, String memberPhone, int ratingStars, String comment, Instant createdAt) {}

    public record TrainerReviewStats(long totalReviews, double averageRating, long fiveStarReviews,
            long reviewsWithComment) {}

    public record TrainerReviewResponse(List<TrainerReviewItem> reviews, TrainerReviewStats stats) {}
}
