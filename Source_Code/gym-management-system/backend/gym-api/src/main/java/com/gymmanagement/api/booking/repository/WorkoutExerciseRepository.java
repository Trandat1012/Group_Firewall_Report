package com.gymmanagement.api.booking.repository;

import com.gymmanagement.api.booking.entity.WorkoutExercise;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkoutExerciseRepository extends JpaRepository<WorkoutExercise, UUID> {
    List<WorkoutExercise> findByBookingIdOrderByDisplayOrderAsc(UUID bookingId);
    void deleteByBookingId(UUID bookingId);
}
