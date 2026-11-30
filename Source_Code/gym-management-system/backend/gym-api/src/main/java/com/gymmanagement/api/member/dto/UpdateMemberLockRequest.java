package com.gymmanagement.api.member.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateMemberLockRequest(@NotNull Boolean locked) {
}
