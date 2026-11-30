package com.gymmanagement.api.booking.service;

import com.gymmanagement.api.booking.dto.WorkoutDtos.WorkoutExerciseItem;
import com.gymmanagement.api.booking.dto.WorkoutDtos.WorkoutLogRequest;
import com.gymmanagement.api.booking.dto.WorkoutDtos.WorkoutLogResponse;
import com.gymmanagement.api.booking.entity.Booking;
import com.gymmanagement.api.booking.entity.BookingStatus;
import com.gymmanagement.api.booking.entity.WorkoutExercise;
import com.gymmanagement.api.booking.repository.BookingRepository;
import com.gymmanagement.api.booking.repository.WorkoutExerciseRepository;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkoutLogService {
    private final BookingRepository bookingRepository;
    private final WorkoutExerciseRepository exerciseRepository;

    public WorkoutLogService(
            BookingRepository bookingRepository,
            WorkoutExerciseRepository exerciseRepository) {
        this.bookingRepository = bookingRepository;
        this.exerciseRepository = exerciseRepository;
    }

    @Transactional
    public WorkoutLogResponse replaceWorkout(
            UUID trainerAccountId,
            UUID bookingId,
            WorkoutLogRequest request) {
        Booking booking = requireBooking(bookingId);
        if (!booking.getTrainer().getAccount().getId().equals(trainerAccountId)) {
            throw new AccessDeniedException("Bạn không phụ trách buổi tập này.");
        }
        if (booking.getStatus() != BookingStatus.CONFIRMED
                && booking.getStatus() != BookingStatus.COMPLETED) {
            throw new IllegalStateException("Chỉ có thể cập nhật nội dung cho buổi tập đã xác nhận.");
        }

        exerciseRepository.deleteByBookingId(bookingId);
        var exercises = new ArrayList<WorkoutExercise>();
        for (int index = 0; index < request.exercises().size(); index++) {
            var item = request.exercises().get(index);
            exercises.add(new WorkoutExercise(
                    booking,
                    item.exerciseName().trim(),
                    item.muscleGroup().trim(),
                    item.sets(),
                    item.reps(),
                    index));
        }
        exerciseRepository.saveAll(exercises);
        return toResponse(booking, exercises);
    }

    @Transactional(readOnly = true)
    public WorkoutLogResponse findOne(UUID accountId, UUID bookingId) {
        Booking booking = requireBooking(bookingId);
        boolean memberOwns = booking.getMember().getAccount().getId().equals(accountId);
        boolean trainerOwns = booking.getTrainer().getAccount().getId().equals(accountId);
        if (!memberOwns && !trainerOwns) {
            throw new AccessDeniedException("Bạn không có quyền xem buổi tập này.");
        }
        return toResponse(
                booking,
                exerciseRepository.findByBookingIdOrderByDisplayOrderAsc(bookingId));
    }

    @Transactional(readOnly = true)
    public List<WorkoutLogResponse> findMemberHistory(UUID memberAccountId) {
        return bookingRepository
                .findByMemberAccountIdAndStatusOrderByScheduledStartAtDesc(
                        memberAccountId,
                        BookingStatus.COMPLETED)
                .stream()
                .map(booking -> toResponse(
                        booking,
                        exerciseRepository.findByBookingIdOrderByDisplayOrderAsc(booking.getId())))
                .toList();
    }

    private Booking requireBooking(UUID bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy buổi tập."));
    }

    private WorkoutLogResponse toResponse(Booking booking, List<WorkoutExercise> exercises) {
        return new WorkoutLogResponse(
                booking.getId(),
                booking.getScheduledStartAt(),
                booking.getScheduledEndAt(),
                booking.getTrainer().getAccount().getDisplayName(),
                booking.getMember().getFullName(),
                exercises.stream()
                        .map(item -> new WorkoutExerciseItem(
                                item.getId(),
                                item.getExerciseName(),
                                item.getMuscleGroup(),
                                item.getSets(),
                                item.getReps()))
                        .toList());
    }
}
