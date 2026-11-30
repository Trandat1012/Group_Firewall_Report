package com.gymmanagement.api.staff.controller;

import com.gymmanagement.api.staff.dto.ReceptionistDtos.*;
import com.gymmanagement.api.staff.service.ReceptionistService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/receptionists")
@PreAuthorize("hasRole('ADMIN')")
public class ReceptionistController {
    private final ReceptionistService service;
    public ReceptionistController(ReceptionistService service) { this.service = service; }

    @GetMapping
    public ReceptionistPage list(@RequestParam(required = false) String query,
            @RequestParam(required = false) String accountStatus, @RequestParam(required = false) String shift,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "15") int size) {
        return service.findAll(query, accountStatus, shift, page, size);
    }

    @GetMapping("/{id}")
    public ReceptionistResponse detail(@PathVariable UUID id) { return service.findById(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountOperationResponse create(@Valid @RequestBody ProfileRequest request) { return service.create(request); }

    @PutMapping("/{id}")
    public ReceptionistResponse update(@PathVariable UUID id, @Valid @RequestBody ProfileRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/active-status")
    public ReceptionistResponse status(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) {
        return service.updateStatus(id, request.active());
    }

    @PostMapping("/{id}/reset-password")
    public AccountOperationResponse reset(@PathVariable UUID id) { return service.resetPassword(id); }
}
