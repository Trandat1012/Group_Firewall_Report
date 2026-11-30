package com.gymmanagement.api.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.notification.dto.NotificationResponse;
import com.gymmanagement.api.notification.dto.RealtimeNotificationMessage;
import com.gymmanagement.api.notification.entity.Notification;
import com.gymmanagement.api.notification.entity.NotificationType;
import com.gymmanagement.api.notification.event.NotificationCreatedEvent;
import com.gymmanagement.api.notification.realtime.RealtimeNotificationPublisher;
import com.gymmanagement.api.notification.repository.NotificationRepository;
import com.gymmanagement.api.notification.service.NotificationService;
import com.gymmanagement.api.shared.security.JwtService;
import com.gymmanagement.api.shared.websocket.StompAuthChannelInterceptor;
import com.gymmanagement.api.shared.websocket.WebSocketConfig;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.converter.MessageConverter;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.util.ReflectionTestUtils;

class RealtimeNotificationTest {

    @Test
    void notificationServicePublishesCreatedEventAfterSaveAndFlush() {
        NotificationRepository repo = mock(NotificationRepository.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);

        UUID accountId = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();
        AppUser recipient = new AppUser("0901234567", "member@test.local", "hash", UserRole.MEMBER, false);
        ReflectionTestUtils.setField(recipient, "id", accountId);

        when(repo.saveAndFlush(org.mockito.ArgumentMatchers.any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            ReflectionTestUtils.setField(n, "id", notifId);
            ReflectionTestUtils.setField(n, "createdAt", Instant.parse("2026-11-27T15:00:00Z"));
            return n;
        });
        when(repo.countByRecipientIdAndReadFalse(accountId)).thenReturn(2L);

        NotificationService service = new NotificationService(repo, eventPublisher);
        service.sendSystemNotification(
                recipient, "Từ chối bảo lưu", "Yêu cầu bảo lưu bị từ chối. Lý do: Thiếu giấy tờ");

        verify(eventPublisher).publishEvent(argThat((Object ev) ->
                ev instanceof NotificationCreatedEvent created
                        && notifId.equals(created.notificationId())
                        && accountId.equals(created.recipientAccountId())
                        && created.payload().unreadCount() == 2L
                        && "Từ chối bảo lưu".equals(created.payload().notification().title())));
    }

    @Test
    void publisherSendsRealtimePayloadToRecipientQueue() {
        SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);

        UUID accountId = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();
        AppUser recipient = new AppUser("0901234567", "member@test.local", "hash", UserRole.MEMBER, false);
        ReflectionTestUtils.setField(recipient, "id", accountId);

        Notification notification = new Notification(
                recipient,
                NotificationType.SYSTEM,
                "Từ chối bảo lưu",
                "Yêu cầu bảo lưu bị từ chối. Lý do: Không hợp lệ",
                "SYSTEM",
                null);
        ReflectionTestUtils.setField(notification, "id", notifId);
        ReflectionTestUtils.setField(notification, "createdAt", Instant.parse("2026-11-27T15:00:00Z"));

        RealtimeNotificationMessage payload = new RealtimeNotificationMessage(
                "NOTIFICATION_CREATED", NotificationResponse.from(notification), 3L);

        RealtimeNotificationPublisher publisher = new RealtimeNotificationPublisher(messagingTemplate);
        publisher.onNotificationCreated(new NotificationCreatedEvent(notifId, accountId, payload));

        verify(messagingTemplate).convertAndSendToUser(
                eq(accountId.toString()),
                eq("/queue/notifications"),
                argThat((RealtimeNotificationMessage msg) ->
                        "NOTIFICATION_CREATED".equals(msg.event())
                                && msg.unreadCount() == 3L
                                && "Từ chối bảo lưu".equals(msg.notification().title())
                                && notifId.equals(msg.notification().id())));
    }

    @Test
    void webSocketMessageConverterSerializesInstantAsIso8601String() {
        ObjectMapper springMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        StompAuthChannelInterceptor interceptor = mock(StompAuthChannelInterceptor.class);
        WebSocketConfig config = new WebSocketConfig(interceptor, springMapper, new String[] {"*"});
        try {
            List<MessageConverter> converters = new ArrayList<>();
            boolean registerDefaults = config.configureMessageConverters(converters);
            assertThat(registerDefaults).isFalse();
            assertThat(converters).hasSize(1);

            AppUser recipient = new AppUser("0901234567", "member@test.local", "hash", UserRole.MEMBER, false);
            Notification notification = new Notification(
                    recipient, NotificationType.SYSTEM, "Từ chối bảo lưu", "Lý do: Test", "SYSTEM", null);
            ReflectionTestUtils.setField(notification, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(notification, "createdAt", Instant.parse("2026-11-27T16:00:00Z"));

            RealtimeNotificationMessage payload = new RealtimeNotificationMessage(
                    "NOTIFICATION_CREATED", NotificationResponse.from(notification), 1L);

            Message<?> serialized = converters.get(0).toMessage(payload, null);
            assertThat(serialized).isNotNull();
            String json = new String((byte[]) serialized.getPayload(), StandardCharsets.UTF_8);
            assertThat(json).contains("\"createdAt\":\"2026-11-27T16:00:00Z\"");
            assertThat(json).contains("\"event\":\"NOTIFICATION_CREATED\"");
        } finally {
            config.destroy();
        }
    }

    @Test
    void stompInterceptorAuthenticatesValidTokenAndBlocksInvalidSubscribe() {
        JwtService jwtService = new JwtService(
                "pulsefit-public-development-jwt-signing-key-2026-extra-long-test",
                900_000L,
                604_800_000L);
        AppUserRepository userRepository = mock(AppUserRepository.class);
        MessageChannel channel = mock(MessageChannel.class);

        UUID accountId = UUID.randomUUID();
        AppUser user = new AppUser("0901234567", "member@test.local", "hash", UserRole.MEMBER, false);
        ReflectionTestUtils.setField(user, "id", accountId);
        when(userRepository.findById(accountId)).thenReturn(Optional.of(user));

        StompAuthChannelInterceptor interceptor = new StompAuthChannelInterceptor(jwtService, userRepository);

        StompHeaderAccessor missingAuth = StompHeaderAccessor.create(StompCommand.CONNECT);
        missingAuth.setLeaveMutable(true);
        Message<byte[]> msgMissing = MessageBuilder.createMessage(new byte[0], missingAuth.getMessageHeaders());
        assertThatThrownBy(() -> interceptor.preSend(msgMissing, channel))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("Thiếu access token");

        String token = jwtService.generateAccessToken(user);
        StompHeaderAccessor validConnect = StompHeaderAccessor.create(StompCommand.CONNECT);
        validConnect.setNativeHeader("Authorization", "Bearer " + token);
        validConnect.setLeaveMutable(true);
        Message<byte[]> msgValid = MessageBuilder.createMessage(new byte[0], validConnect.getMessageHeaders());
        interceptor.preSend(msgValid, channel);
        assertThat(validConnect.getUser()).isNotNull();
        assertThat(validConnect.getUser().getName()).isEqualTo(accountId.toString());

        StompHeaderAccessor validSub = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        validSub.setUser(validConnect.getUser());
        validSub.setDestination("/user/queue/notifications");
        validSub.setLeaveMutable(true);
        Message<byte[]> msgSubOk = MessageBuilder.createMessage(new byte[0], validSub.getMessageHeaders());
        assertThat(interceptor.preSend(msgSubOk, channel)).isNotNull();

        StompHeaderAccessor badSub = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        badSub.setUser(validConnect.getUser());
        badSub.setDestination("/topic/all");
        badSub.setLeaveMutable(true);
        Message<byte[]> msgSubBad = MessageBuilder.createMessage(new byte[0], badSub.getMessageHeaders());
        assertThatThrownBy(() -> interceptor.preSend(msgSubBad, channel))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("Không được phép đăng ký kênh này");
    }
}
