package com.gymmanagement.api.notification.event;

import com.gymmanagement.api.notification.dto.RealtimeNotificationMessage;
import java.util.UUID;

public record NotificationCreatedEvent(
        UUID notificationId,
        UUID recipientAccountId,
        RealtimeNotificationMessage payload) {
}
