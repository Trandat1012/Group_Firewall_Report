package com.gymmanagement.api.notification.realtime;

import com.gymmanagement.api.notification.event.NotificationCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class RealtimeNotificationPublisher {
    private static final Logger log = LoggerFactory.getLogger(RealtimeNotificationPublisher.class);
    public static final String USER_QUEUE = "/queue/notifications";

    private final SimpMessagingTemplate messagingTemplate;

    public RealtimeNotificationPublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotificationCreated(NotificationCreatedEvent event) {
        try {
            messagingTemplate.convertAndSendToUser(
                    event.recipientAccountId().toString(),
                    USER_QUEUE,
                    event.payload());
            log.info("[WS] Đã đẩy thông báo realtime {} tới accountId={}",
                    event.notificationId(), event.recipientAccountId());
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo realtime {}: {}",
                    event.notificationId(), ex.getMessage(), ex);
        }
    }
}
