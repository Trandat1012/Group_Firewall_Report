package com.gymmanagement.api.booking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.gymmanagement.api.booking.entity.Booking;
import com.gymmanagement.api.booking.entity.BookingStatus;
import com.gymmanagement.api.booking.entity.Review;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class BookingDtos {
    private BookingDtos() {}

    public record CreateBookingRequest(@NotNull UUID availabilityId, @Size(max = 500) String notes) {
        public CreateBookingRequest(UUID availabilityId) {
            this(availabilityId, null);
        }
    }
    public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {}
    public record ReviewRequest(@Min(1) @Max(5) int ratingStars, @Size(max = 2000) String comment) {}

    public record BookingResponse(
            UUID id,
            UUID memberId,
            String memberName,
            String memberPhone,
            String memberEmail,
            String memberAvatarUrl,
            UUID trainerId,
            String trainerName,
            String trainerAvatarUrl,
            UUID availabilityId,
            Instant scheduledStartAt,
            Instant scheduledEndAt,
            BookingStatus status,
            String rejectionReason,
            String cancelReason,
            Instant confirmedAt,
            Instant cancelledAt,
            Instant completedAt,
            Integer ratingStars,
            String reviewComment,
            String memberNotes,
            @JsonInclude(JsonInclude.Include.NON_NULL) Integer remainingPtSessions) {
        public static BookingResponse of(Booking booking, Review review) {
            return from(booking, review, booking.getSubscription().getRemainingPtSessions());
        }

        public static BookingResponse of(Booking booking, Review review, int availablePtSessions) {
            return from(booking, review, availablePtSessions);
        }

        public static BookingResponse forTrainer(Booking booking, Review review) {
            return from(booking, review, null);
        }

        private static BookingResponse from(Booking booking, Review review, Integer remainingPtSessions) {
            var member = booking.getMember();
            var trainer = booking.getTrainer();
            return new BookingResponse(booking.getId(), member.getId(), member.getFullName(), member.getPhone(),
                    member.getEmail(), member.getAvatarUrl(), trainer.getId(),
                    trainer.getAccount().getDisplayName(), trainer.getAvatarUrl(), booking.getAvailability().getId(),
                    booking.getScheduledStartAt(), booking.getScheduledEndAt(), booking.getStatus(),
                    booking.getRejectionReason(), booking.getCancelReason(), booking.getConfirmedAt(),
                    booking.getCancelledAt(), booking.getCompletedAt(),
                    review == null ? null : review.getRatingStars(), review == null ? null : review.getComment(),
                    booking.getMemberNotes(), remainingPtSessions);
        }
    }
}
