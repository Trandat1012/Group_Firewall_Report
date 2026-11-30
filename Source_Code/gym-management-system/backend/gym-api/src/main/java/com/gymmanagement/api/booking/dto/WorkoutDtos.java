package com.gymmanagement.api.booking.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class WorkoutDtos {
    private WorkoutDtos() {
    }

    public record WorkoutExerciseRequest(
            @NotBlank @Size(max = 120) String exerciseName,
            @NotBlank @Size(max = 40) String muscleGroup,
            @Min(1) @Max(30) int sets,
            @Min(1) @Max(200) int reps) {
    }

    public record WorkoutLogRequest(
            @NotEmpty @Size(max = 30) List<@Valid WorkoutExerciseRequest> exercises) {
    }

    public record WorkoutExerciseItem(
            UUID id,
            String exerciseName,
            String muscleGroup,
            int sets,
            int reps) {
    }

    public record WorkoutLogResponse(
            UUID bookingId,
            Instant scheduledStartAt,
            Instant scheduledEndAt,
            String trainerName,
            String memberName,
            List<WorkoutExerciseItem> exercises) {
    }
}
