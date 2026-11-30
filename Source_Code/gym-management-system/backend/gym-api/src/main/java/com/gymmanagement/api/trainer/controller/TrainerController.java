package com.gymmanagement.api.trainer.controller;

import com.gymmanagement.api.trainer.dto.TrainerDtos.AvailabilityResponse;
import com.gymmanagement.api.trainer.dto.TrainerDtos.CreateTrainerRequest;
import com.gymmanagement.api.trainer.dto.TrainerDtos.RecurringAvailabilityRequest;
import com.gymmanagement.api.trainer.dto.TrainerDtos.TrainerResponse;
import com.gymmanagement.api.trainer.dto.TrainerDtos.UpdateAvailabilityRequest;
import com.gymmanagement.api.trainer.dto.TrainerDtos.UpdateTrainerRequest;
import com.gymmanagement.api.trainer.dto.TrainerDtos.UpdateTrainerStatusRequest;
import com.gymmanagement.api.trainer.service.TrainerService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/trainers")
public class TrainerController {
    private final TrainerService service;

    public TrainerController(TrainerService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("hasAnyRole('MEMBER','ADMIN')")
    public List<TrainerResponse> findAll() { return service.findAll(); }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public TrainerResponse create(@Valid @RequestBody CreateTrainerRequest request) {
        return service.create(request);
    }

    @GetMapping("/{trainerId}")
    @PreAuthorize("hasAnyRole('MEMBER','ADMIN')")
    public TrainerResponse findById(@PathVariable UUID trainerId) { return service.findById(trainerId); }

    @PutMapping("/{trainerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public TrainerResponse update(@PathVariable UUID trainerId,
            @Valid @RequestBody UpdateTrainerRequest request) {
        return service.update(trainerId, request);
    }

    @PatchMapping("/{trainerId}/active-status")
    @PreAuthorize("hasRole('ADMIN')")
    public TrainerResponse updateActiveStatus(@PathVariable UUID trainerId,
            @Valid @RequestBody UpdateTrainerStatusRequest request) {
        return service.updateActiveStatus(trainerId, request.active());
    }

    @GetMapping("/{trainerId}/availability")
    @PreAuthorize("hasRole('MEMBER')")
    public List<AvailabilityResponse> publicAvailability(@PathVariable UUID trainerId,
            @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
        Instant start = from == null ? Instant.now() : from;
        return service.findPublicAvailability(trainerId, start,
                to == null ? start.plus(90, ChronoUnit.DAYS) : to);
    }

    @GetMapping("/me/profile")
    @PreAuthorize("hasRole('TRAINER')")
    public TrainerResponse myProfile(Authentication authentication) {
        return service.findMine(accountId(authentication));
    }

    @GetMapping("/me/availability")
    @PreAuthorize("hasRole('TRAINER')")
    public List<AvailabilityResponse> myAvailability(Authentication authentication,
            @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
        Instant start = from == null ? Instant.now().minus(1, ChronoUnit.DAYS) : from;
        return service.findMineAvailability(accountId(authentication), start,
                to == null ? start.plus(90, ChronoUnit.DAYS) : to);
    }

    @PostMapping("/me/availability/recurring")
    @PreAuthorize("hasRole('TRAINER')")
    public List<AvailabilityResponse> createRecurring(Authentication authentication,
            @Valid @RequestBody RecurringAvailabilityRequest request) {
        return service.createRecurring(accountId(authentication), request);
    }

    @PutMapping("/me/availability/{slotId}")
    @PreAuthorize("hasRole('TRAINER')")
    public AvailabilityResponse updateSlot(Authentication authentication, @PathVariable UUID slotId,
            @Valid @RequestBody UpdateAvailabilityRequest request) {
        return service.updateSlot(accountId(authentication), slotId, request.startAt());
    }

    @DeleteMapping("/me/availability/{slotId}")
    @PreAuthorize("hasRole('TRAINER')")
    public ResponseEntity<Void> removeSlot(Authentication authentication, @PathVariable UUID slotId) {
        service.removeSlot(accountId(authentication), slotId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/me/availability/{slotId}/block")
    @PreAuthorize("hasRole('TRAINER')")
    public AvailabilityResponse blockSlot(Authentication authentication, @PathVariable UUID slotId) {
        return service.blockSlot(accountId(authentication), slotId);
    }

    @PatchMapping("/me/availability/{slotId}/reopen")
    @PreAuthorize("hasRole('TRAINER')")
    public AvailabilityResponse reopenSlot(Authentication authentication, @PathVariable UUID slotId) {
        return service.reopenSlot(accountId(authentication), slotId);
    }

    private UUID accountId(Authentication authentication) { return UUID.fromString(authentication.getName()); }
}
