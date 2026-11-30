package com.gymmanagement.api.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.member.entity.Gender;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.membership.dto.RejectHoldRequestRequest;
import com.gymmanagement.api.membership.entity.HoldRequest;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.repository.HoldRequestRepository;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.membership.repository.MembershipPackageRepository;
import com.gymmanagement.api.membership.service.AdminHoldRequestService;
import com.gymmanagement.api.notification.dto.RealtimeNotificationMessage;
import com.gymmanagement.api.shared.security.JwtService;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:ws_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
            "spring.datasource.driver-class-name=org.h2.Driver",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "auth.demo-seed.enabled=false",
            "auth.bootstrap-admin.enabled=false"
        })
class WebSocketRealtimeIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MembershipPackageRepository packageRepository;

    @Autowired
    private MemberSubscriptionRepository subscriptionRepository;

    @Autowired
    private HoldRequestRepository holdRequestRepository;

    @Autowired
    private AdminHoldRequestService adminHoldRequestService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void rejectHoldRequestDeliversRealtimeNotificationOverStomp() throws Exception {
        AppUser adminUser = userRepository.saveAndFlush(
                new AppUser("0999888777", "ws.admin@test.local", "hash", UserRole.ADMIN, false));
        AppUser memberUser = userRepository.saveAndFlush(
                new AppUser("0988777666", "ws.member@test.local", "hash", UserRole.MEMBER, false));
        Member member = memberRepository.saveAndFlush(new Member(
                "Hội viên WS", memberUser.getPhone(), memberUser.getEmail(),
                LocalDate.of(2000, 1, 1), Gender.MALE, "099887766554",
                "TP.HCM", null, memberUser));
        MembershipPackage pkg = packageRepository.saveAndFlush(new MembershipPackage(
                "PKG-WS-" + UUID.randomUUID().toString().substring(0, 6),
                "Gói 12T", "Test WS", 365, BigDecimal.valueOf(3_000_000), 0, adminUser));
        LocalDate today = LocalDate.now();
        MemberSubscription sub = subscriptionRepository.saveAndFlush(new MemberSubscription(
                member, pkg, adminUser, today.minusDays(5), today.plusDays(360)));
        HoldRequest holdRequest = holdRequestRepository.saveAndFlush(new HoldRequest(
                sub, today.plusDays(3), today.plusDays(3).plusMonths(6), "Bận công tác"));

        String accessToken = jwtService.generateAccessToken(memberUser);

        WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter jacksonConverter = new MappingJackson2MessageConverter();
        jacksonConverter.setObjectMapper(objectMapper);
        stompClient.setMessageConverter(jacksonConverter);

        WebSocketHttpHeaders handshakeHeaders = new WebSocketHttpHeaders();
        handshakeHeaders.setOrigin("http://any-origin.example:55555");

        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + accessToken);

        BlockingQueue<RealtimeNotificationMessage> receivedPayloads = new LinkedBlockingQueue<>();
        BlockingQueue<Throwable> errors = new LinkedBlockingQueue<>();

        StompSession session = stompClient.connectAsync(
                        "ws://localhost:" + port + "/ws",
                        handshakeHeaders,
                        connectHeaders,
                        new StompSessionHandlerAdapter() {
                            @Override
                            public void handleTransportError(StompSession s, Throwable ex) {
                                errors.offer(ex);
                            }

                            @Override
                            public void handleException(
                                    StompSession s,
                                    org.springframework.messaging.simp.stomp.StompCommand c,
                                    StompHeaders h,
                                    byte[] p,
                                    Throwable ex) {
                                errors.offer(ex);
                            }
                        })
                .get(5, TimeUnit.SECONDS);

        try {
            session.subscribe("/user/queue/notifications", new StompFrameHandler() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return RealtimeNotificationMessage.class;
                }

                @Override
                public void handleFrame(StompHeaders headers, Object payload) {
                    receivedPayloads.offer((RealtimeNotificationMessage) payload);
                }
            });

            Thread.sleep(300);

            adminHoldRequestService.rejectRequest(
                    holdRequest.getId(),
                    new RejectHoldRequestRequest("Không đủ minh chứng"),
                    adminUser.getId());

            RealtimeNotificationMessage message = receivedPayloads.poll(5, TimeUnit.SECONDS);
            assertThat(errors).isEmpty();
            assertThat(message).isNotNull();
            assertThat(message.event()).isEqualTo("NOTIFICATION_CREATED");
            assertThat(message.unreadCount()).isEqualTo(1L);
            assertThat(message.notification().title()).isEqualTo("Từ chối bảo lưu");
            assertThat(message.notification().content()).contains("Không đủ minh chứng");
        } finally {
            session.disconnect();
            stompClient.stop();
        }
    }
}
