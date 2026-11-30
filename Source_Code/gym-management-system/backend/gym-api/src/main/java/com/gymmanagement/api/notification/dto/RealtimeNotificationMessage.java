package com.gymmanagement.api.notification.dto;

public record RealtimeNotificationMessage(
        String event,
        NotificationResponse notification,
        long unreadCount) {
}
