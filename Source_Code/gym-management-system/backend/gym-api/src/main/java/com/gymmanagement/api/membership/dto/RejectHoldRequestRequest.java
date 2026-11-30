package com.gymmanagement.api.membership.dto;

import jakarta.validation.constraints.NotBlank;

public record RejectHoldRequestRequest(
        @NotBlank(message = "Rejection reason must not be blank")
        String rejectReason
) {}
