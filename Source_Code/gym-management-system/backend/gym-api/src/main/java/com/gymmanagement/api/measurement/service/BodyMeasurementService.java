package com.gymmanagement.api.measurement.service;

import com.gymmanagement.api.measurement.dto.BodyMeasurementResponse;
import com.gymmanagement.api.measurement.repository.BodyMeasurementRepository;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import com.gymmanagement.api.trainer.repository.TrainerRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BodyMeasurementService {
    private final BodyMeasurementRepository measurementRepository;
    private final MemberRepository memberRepository;
    private final TrainerRepository trainerRepository;

    public BodyMeasurementService(
            BodyMeasurementRepository measurementRepository,
            MemberRepository memberRepository,
            TrainerRepository trainerRepository) {
        this.measurementRepository = measurementRepository;
        this.memberRepository = memberRepository;
        this.trainerRepository = trainerRepository;
    }

    @Transactional(readOnly = true)
    public List<BodyMeasurementResponse> findByMember(UUID memberId) {
        return measurementRepository
                .findByMemberIdOrderByMeasuredAtDesc(memberId)
                .stream()
                .map(BodyMeasurementResponse::from)
                .toList();
    }

    @Transactional
    public BodyMeasurementResponse createMeasurement(
            com.gymmanagement.api.member.entity.Member member,
            com.gymmanagement.api.measurement.dto.CreateBodyMeasurementRequest request,
            com.gymmanagement.api.trainer.entity.Trainer enteredBy) {
        // Reload the trainer inside this transaction. The controller receives a
        // detached Trainer instance and accessing its lazy account while mapping
        // the response used to cause a LazyInitializationException (HTTP 500).
        var managedTrainer = trainerRepository.findById(enteredBy.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy huấn luyện viên."));
        var managedMember = memberRepository.findById(member.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội viên."));

        com.gymmanagement.api.measurement.entity.BodyMeasurement measurement = 
                new com.gymmanagement.api.measurement.entity.BodyMeasurement(
                        managedMember,
                        managedTrainer,
                        null,
                        java.time.Instant.now(),
                        request.weightKg(),
                        request.bodyFatPercent(),
                        request.muscleMassKg(),
                        request.bodyWaterPercent(),
                        request.proteinPercent(),
                        request.note()
                );
        
        measurement = measurementRepository.save(measurement);
        return BodyMeasurementResponse.from(measurement);
    }
}
