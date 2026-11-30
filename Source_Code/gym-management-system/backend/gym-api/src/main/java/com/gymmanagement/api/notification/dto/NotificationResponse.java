package com.gymmanagement.api.notification.dto;

import com.gymmanagement.api.notification.entity.Notification;
import com.gymmanagement.api.notification.entity.NotificationType;
import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        NotificationType type,
        String title,
        String content,
        boolean read,
        Instant createdAt,
        Instant readAt,
        String referenceType,
        UUID referenceId) {
    public static NotificationResponse from(Notification value) {
        return new NotificationResponse(value.getId(), value.getType(), value.getTitle(), value.getContent(),
                value.isRead(), value.getCreatedAt(), value.getReadAt(), value.getReferenceType(),
                value.getReferenceId());
    }
}
