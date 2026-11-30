package com.gymmanagement.api.membership.controller;

import com.gymmanagement.api.membership.dto.MembershipPackageRequest;
import com.gymmanagement.api.membership.dto.MembershipPackageResponse;
import com.gymmanagement.api.membership.dto.MembershipPackageStatusRequest;
import com.gymmanagement.api.membership.service.MembershipPackageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/packages")
public class MembershipPackageController {
    private final MembershipPackageService packageService;

    public MembershipPackageController(MembershipPackageService packageService) {
        this.packageService = packageService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','MEMBER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Danh sách gói tập phòng gym")
    public List<MembershipPackageResponse> findAll() {
        return packageService.findAll();
    }

    @GetMapping("/public")
    @Operation(summary = "Danh sách gói tập đang kinh doanh dành cho khách")
    public List<MembershipPackageResponse> findActive() {
        return packageService.findActive();
    }

    @GetMapping("/{packageId}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','MEMBER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Chi tiết gói tập")
    public MembershipPackageResponse findById(@PathVariable UUID packageId) {
        return packageService.findById(packageId);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Tạo mới gói tập")
    public MembershipPackageResponse create(@Valid @RequestBody MembershipPackageRequest request, Authentication authentication) {
        return packageService.create(request, UUID.fromString(authentication.getName()));
    }

    @PutMapping("/{packageId}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Cập nhật thông tin gói tập")
    public MembershipPackageResponse update(
            @PathVariable UUID packageId,
            @Valid @RequestBody MembershipPackageRequest request) {
        return packageService.update(packageId, request);
    }

    @PatchMapping("/{packageId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Cập nhật trạng thái kinh doanh gói tập")
    public MembershipPackageResponse updateStatus(
            @PathVariable UUID packageId,
            @Valid @RequestBody MembershipPackageStatusRequest request) {
        return packageService.updateStatus(packageId, request);
    }
}
