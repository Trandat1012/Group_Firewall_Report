package com.gymmanagement.api.membership.dto;

import com.gymmanagement.api.membership.entity.HoldRequest;
import com.gymmanagement.api.membership.entity.HoldRequestStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record HoldRequestResponse(
        UUID id,
        UUID memberId,
        String memberName,
        String reason,
        LocalDate startDate,
        LocalDate endDate,
        HoldRequestStatus status,
        Instant submittedAt,
        Instant processedAt,
        String adminNote,
        String rejectionReason,
        Instant endedEarlyAt,
        LocalDate actualEndDate
) {
    public static HoldRequestResponse from(HoldRequest request) {
        return new HoldRequestResponse(
                request.getId(),
                request.getSubscription().getMember().getId(),
                request.getSubscription().getMember().getFullName(),
                request.getReason(),
                request.getRequestedStartDate(),
                request.getRequestedEndDate(),
                request.getStatus(),
                request.getSubmittedAt(),
                request.getProcessedAt(),
                vietnameseAdminNote(request.getAdminNote()),
                request.getRejectionReason(),
                request.getEndedEarlyAt(),
                request.getActualEndDate()
        );
    }

    private static String vietnameseAdminNote(String note) {
        if (note == null) return null;
        return switch (note.trim()) {
            case "Approved via Admin Portal", "Approved by admin" -> "Đã duyệt trên cổng quản trị";
            case "Rejected via Admin Portal", "Rejected by admin" -> "Đã từ chối trên cổng quản trị";
            default -> note;
        };
    }
}
