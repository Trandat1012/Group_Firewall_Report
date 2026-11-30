package com.gymmanagement.api.membership.controller;

import com.gymmanagement.api.membership.dto.HoldRequestResponse;
import com.gymmanagement.api.membership.dto.RejectHoldRequestRequest;
import com.gymmanagement.api.membership.entity.HoldRequestStatus;
import com.gymmanagement.api.membership.service.AdminHoldRequestService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/hold-requests")
@PreAuthorize("hasRole('ADMIN')")
public class AdminHoldRequestController {

    private final AdminHoldRequestService service;

    public AdminHoldRequestController(AdminHoldRequestService service) {
        this.service = service;
    }

    @GetMapping("/pending")
    public ResponseEntity<Page<HoldRequestResponse>> getPendingRequests(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("submittedAt").ascending());
        return ResponseEntity.ok(service.getPendingRequests(pageable));
    }

    @GetMapping
    public ResponseEntity<Page<HoldRequestResponse>> getRequests(
            @RequestParam(required = false) HoldRequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("submittedAt").descending());
        return ResponseEntity.ok(service.getRequests(status, pageable));
    }

    @PutMapping("/{id}/approve")
    public ResponseEntity<Void> approveHoldRequest(
            @PathVariable UUID id,
            Authentication authentication) {
        service.approveRequest(id, UUID.fromString(authentication.getName()));
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<Void> rejectHoldRequest(
            @PathVariable UUID id,
            @Valid @RequestBody RejectHoldRequestRequest request,
            Authentication authentication) {
        service.rejectRequest(id, request, UUID.fromString(authentication.getName()));
        return ResponseEntity.ok().build();
    }
}
