package com.gymmanagement.api.attendance.repository;

import com.gymmanagement.api.attendance.entity.TrainerCheckInRecord;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import java.time.Instant;
import java.util.List;

public interface TrainerCheckInRecordRepository extends JpaRepository<TrainerCheckInRecord, UUID> {
    List<TrainerCheckInRecord> findByTrainerIdAndCheckOutTimeIsNullOrderByCheckInTimeDesc(
            UUID trainerId);

    @EntityGraph(attributePaths = {"trainer", "trainer.account"})
    List<TrainerCheckInRecord> findByCheckInTimeBetweenOrderByCheckInTimeDesc(
            Instant from, Instant to);

    long countByCheckInTimeBetween(Instant from, Instant to);
    long countByCheckInTimeBetweenAndCheckOutTimeIsNull(Instant from, Instant to);
}
