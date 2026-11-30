package com.gymmanagement.api.notification.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.notification.dto.NotificationResponse;
import com.gymmanagement.api.notification.dto.RealtimeNotificationMessage;
import com.gymmanagement.api.notification.entity.Notification;
import com.gymmanagement.api.notification.entity.NotificationType;
import com.gymmanagement.api.notification.event.NotificationCreatedEvent;
import com.gymmanagement.api.notification.repository.NotificationRepository;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final NotificationRepository repository;
    private final ApplicationEventPublisher eventPublisher;

    public NotificationService(
            NotificationRepository repository,
            ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void send(AppUser recipient, String title, String content, UUID bookingId) {
        Notification notification = new Notification(
                recipient, NotificationType.BOOKING, title, content, "BOOKING", bookingId);
        Notification saved = repository.saveAndFlush(notification);
        publishCreatedEvent(saved != null ? saved : notification, recipient);
    }

    @Transactional
    public void sendSystemNotification(AppUser recipient, String title, String content) {
        Notification notification = new Notification(
                recipient, NotificationType.SYSTEM, title, content, "SYSTEM", null);
        Notification saved = repository.saveAndFlush(notification);
        publishCreatedEvent(saved != null ? saved : notification, recipient);
    }

    private void publishCreatedEvent(Notification notification, AppUser recipient) {
        if (notification.getId() != null && recipient != null && recipient.getId() != null) {
            UUID recipientId = recipient.getId();
            long unreadCount = repository.countByRecipientIdAndReadFalse(recipientId);
            RealtimeNotificationMessage payload = new RealtimeNotificationMessage(
                    "NOTIFICATION_CREATED",
                    NotificationResponse.from(notification),
                    unreadCount);
            eventPublisher.publishEvent(
                    new NotificationCreatedEvent(notification.getId(), recipientId, payload));
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> findMine(UUID accountId) {
        return repository.findTop100ByRecipientIdOrderByCreatedAtDesc(accountId).stream()
                .map(NotificationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID accountId) {
        return repository.countByRecipientIdAndReadFalse(accountId);
    }

    @Transactional
    public NotificationResponse markRead(UUID accountId, UUID notificationId) {
        Notification notification = repository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo"));
        if (!notification.getRecipient().getId().equals(accountId)) {
            throw new AccessDeniedException("Thông báo không thuộc tài khoản hiện tại");
        }
        if (!notification.isRead()) notification.markAsRead(Instant.now());
        return NotificationResponse.from(notification);
    }

    @Transactional
    public long markAllRead(UUID accountId) {
        List<Notification> unread = repository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(accountId);
        Instant readAt = Instant.now();
        unread.forEach(notification -> notification.markAsRead(readAt));
        return unread.size();
    }
}
