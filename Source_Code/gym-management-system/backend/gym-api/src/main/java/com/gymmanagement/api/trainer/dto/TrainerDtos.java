package com.gymmanagement.api.trainer.dto;

import com.gymmanagement.api.booking.entity.AvailabilityStatus;
import com.gymmanagement.api.booking.entity.PTAvailability;
import com.gymmanagement.api.trainer.entity.Trainer;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class TrainerDtos {
    private TrainerDtos() {}

    public record TrainerResponse(
            UUID id,
            String fullName,
            String phone,
            String email,
            String employeeCode,
            LocalDate hireDate,
            String specialization,
            int experienceYears,
            String certificate,
            String biography,
            String avatarUrl,
            double averageRating,
            long reviewCount,
            boolean active) {
        public static TrainerResponse of(Trainer trainer, double averageRating, long reviewCount) {
            var account = trainer.getAccount();
            return new TrainerResponse(trainer.getId(), account.getDisplayName(), account.getPhone(),
                    account.getEmail(), trainer.getEmployeeCode(), trainer.getHireDate(),
                    trainer.getSpecialization(), trainer.getExperienceYears(), trainer.getCertificate(),
                    trainer.getBiography(), trainer.getAvatarUrl(), averageRating, reviewCount,
                    account.isEnabled() && !account.isLocked());
        }
    }

    public record AvailabilityResponse(
            UUID id, UUID trainerId, Instant startAt, Instant endAt, AvailabilityStatus status) {
        public static AvailabilityResponse from(PTAvailability value) {
            return new AvailabilityResponse(value.getId(), value.getTrainer().getId(), value.getStartAt(),
                    value.getEndAt(), value.getStatus());
        }
    }

    public record RecurringAvailabilityRequest(
            @NotNull @FutureOrPresent LocalDate startDate,
            @NotNull LocalDate endDate,
            @NotEmpty List<DayOfWeek> daysOfWeek,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime) {}

    public record UpdateAvailabilityRequest(@NotNull Instant startAt) {}

    public record CreateTrainerRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Pattern(regexp = "^[0-9+]{9,15}$") String phone,
            @NotBlank @Email @Size(max = 255) String email,
            @Size(max = 30) String employeeCode,
            @NotNull @PastOrPresent LocalDate hireDate,
            @NotBlank @Size(max = 255) String specialization,
            @Min(0) @Max(80) int experienceYears,
            @Size(max = 500) String certificate,
            @Size(max = 2000) String biography,
            @Size(max = 500) String avatarUrl) {}

    public record UpdateTrainerRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Pattern(regexp = "^[0-9+]{9,15}$") String phone,
            @NotBlank @Email @Size(max = 255) String email,
            @Size(max = 30) String employeeCode,
            @NotNull @PastOrPresent LocalDate hireDate,
            @NotBlank @Size(max = 255) String specialization,
            @Min(0) @Max(80) int experienceYears,
            @Size(max = 500) String certificate,
            @Size(max = 2000) String biography,
            @Size(max = 500) String avatarUrl) {}

    public record UpdateTrainerStatusRequest(boolean active) {}
}
