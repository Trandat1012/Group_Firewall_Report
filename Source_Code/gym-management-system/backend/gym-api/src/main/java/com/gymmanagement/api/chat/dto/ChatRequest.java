package com.gymmanagement.api.chat.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

public record ChatRequest(
        @NotBlank(message = "Message must not be empty")
        String message,
        List<HistoryItem> history
) {
    public record HistoryItem(String role, String text) {}
}
