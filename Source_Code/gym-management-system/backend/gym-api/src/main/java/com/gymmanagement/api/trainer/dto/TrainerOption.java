package com.gymmanagement.api.trainer.dto;

import java.util.UUID;

public record TrainerOption(
        UUID id,
        String fullName,
        String employeeCode,
        boolean active) {
}
