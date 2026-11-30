package com.gymmanagement.api.membership.controller;

import com.gymmanagement.api.membership.dto.HoldRequestResponse;
import com.gymmanagement.api.membership.dto.SubmitHoldRequestRequest;
import com.gymmanagement.api.membership.service.MemberHoldRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/hold-requests")
@PreAuthorize("hasRole('MEMBER')")
@SecurityRequirement(name = "bearerAuth")
public class MemberHoldRequestController {

    private final MemberHoldRequestService service;

    public MemberHoldRequestController(MemberHoldRequestService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Gửi yêu cầu bảo lưu gói tập")
    public ResponseEntity<HoldRequestResponse> submit(
            @Valid @RequestBody SubmitHoldRequestRequest request,
            Authentication authentication) {
        UUID accountId = UUID.fromString(authentication.getName());
        HoldRequestResponse response = service.submitHoldRequest(accountId, request);
        return ResponseEntity.created(URI.create("/api/v1/hold-requests/" + response.id()))
                .body(response);
    }

    @GetMapping
    @Operation(summary = "Danh sách yêu cầu bảo lưu của tôi")
    public List<HoldRequestResponse> myRequests(Authentication authentication) {
        UUID accountId = UUID.fromString(authentication.getName());
        return service.getMyHoldRequests(accountId);
    }
}
