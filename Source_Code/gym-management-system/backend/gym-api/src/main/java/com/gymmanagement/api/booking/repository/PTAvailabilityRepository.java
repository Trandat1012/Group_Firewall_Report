package com.gymmanagement.api.booking.repository;

import com.gymmanagement.api.booking.entity.AvailabilityStatus;
import com.gymmanagement.api.booking.entity.PTAvailability;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface PTAvailabilityRepository extends JpaRepository<PTAvailability, UUID> {
    List<PTAvailability> findByTrainerIdAndStatusAndStartAtBetweenOrderByStartAtAsc(
            UUID trainerId, AvailabilityStatus status, Instant from, Instant to);

    List<PTAvailability> findByTrainerIdAndStartAtBetweenOrderByStartAtAsc(
            UUID trainerId, Instant from, Instant to);

    boolean existsByTrainerIdAndStartAt(UUID trainerId, Instant startAt);
    boolean existsByTrainerIdAndStartAtLessThanAndEndAtGreaterThan(
            UUID trainerId, Instant requestedEnd, Instant requestedStart);
    boolean existsByTrainerIdAndIdNotAndStartAtLessThanAndEndAtGreaterThan(
            UUID trainerId, UUID excludedId, Instant requestedEnd, Instant requestedStart);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from PTAvailability a where a.id = :id")
    Optional<PTAvailability> findLockedById(@Param("id") UUID id);
}
