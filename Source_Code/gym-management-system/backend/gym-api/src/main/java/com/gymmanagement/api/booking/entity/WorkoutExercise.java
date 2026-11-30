package com.gymmanagement.api.booking.entity;

import com.gymmanagement.api.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "workout_exercises")
public class WorkoutExercise extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @Column(name = "exercise_name", nullable = false, length = 120)
    private String exerciseName;

    @Column(name = "muscle_group", nullable = false, length = 40)
    private String muscleGroup;

    @Column(name = "sets_count", nullable = false)
    private int sets;

    @Column(name = "reps_count", nullable = false)
    private int reps;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected WorkoutExercise() {
    }

    public WorkoutExercise(
            Booking booking,
            String exerciseName,
            String muscleGroup,
            int sets,
            int reps,
            int displayOrder) {
        this.booking = booking;
        this.exerciseName = exerciseName;
        this.muscleGroup = muscleGroup;
        this.sets = sets;
        this.reps = reps;
        this.displayOrder = displayOrder;
    }

    public String getExerciseName() { return exerciseName; }
    public String getMuscleGroup() { return muscleGroup; }
    public int getSets() { return sets; }
    public int getReps() { return reps; }
    public int getDisplayOrder() { return displayOrder; }
}
