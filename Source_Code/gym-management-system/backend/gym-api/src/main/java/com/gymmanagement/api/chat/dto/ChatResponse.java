package com.gymmanagement.api.chat.dto;

public record ChatResponse(
        String reply,
        String action,
        String targetId
) {}
