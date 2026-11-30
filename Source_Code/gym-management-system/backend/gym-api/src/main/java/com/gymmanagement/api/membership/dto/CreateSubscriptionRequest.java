package com.gymmanagement.api.membership.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record CreateSubscriptionRequest(
        @NotNull(message = "Vui lòng chọn gói tập")
        UUID packageId,
        LocalDate startDate
) {}
