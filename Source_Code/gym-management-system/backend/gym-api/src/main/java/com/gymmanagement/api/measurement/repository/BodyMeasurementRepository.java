package com.gymmanagement.api.measurement.repository;

import com.gymmanagement.api.measurement.entity.BodyMeasurement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BodyMeasurementRepository extends JpaRepository<BodyMeasurement, UUID> {
    @EntityGraph(attributePaths = {"enteredBy", "enteredBy.account"})
    List<BodyMeasurement> findByMemberIdOrderByMeasuredAtDesc(UUID memberId);

    @EntityGraph(attributePaths = {"enteredBy", "enteredBy.account"})
    Optional<BodyMeasurement> findFirstByMemberIdOrderByMeasuredAtDesc(UUID memberId);

    List<BodyMeasurement> findByEnteredByIdOrderByMeasuredAtDesc(UUID trainerId);
    List<BodyMeasurement> findByTrainingSessionIdOrderByMeasuredAtAsc(UUID trainingSessionId);
}
