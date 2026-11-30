# Checklist: Gửi thông báo Realtime về Mobile App (WebSocket + STOMP)

## 0. Bối cảnh & mục tiêu

**Hiện trạng**

- Backend chỉ **lưu** thông báo vào bảng `notifications` qua `NotificationService.sendSystemNotification(...)` / `send(...)` (được gọi khi Admin duyệt/từ chối bảo lưu, scheduler bắt đầu/kết thúc bảo lưu, booking PT...).
- Mobile App lấy thông báo bằng `GET /api/v1/notifications` thông qua `notificationsProvider` (`FutureProvider`) → chỉ gọi **1 lần** khi mở màn hình, muốn thấy thông báo mới phải kéo làm mới / mở lại app.

**Mục tiêu**

1. Ngay khi backend tạo thông báo, server **đẩy (push)** thông báo đó tới đúng tài khoản đang mở app, không cần reload.
2. Thông báo mới tự **chèn lên đầu** danh sách trong mục *Thông báo* và **badge số chưa đọc** ở trang chủ tăng ngay.
3. Hiện một **banner/SnackBar** nhỏ trong app ("Từ chối bảo lưu – Lý do: ...") để người dùng biết có thông báo mới.
4. Khi mất mạng / token hết hạn → tự làm mới token & kết nối lại; khi kết nối lại thì đồng bộ lại danh sách từ REST để không bị sót.

**Giải pháp chọn: WebSocket + STOMP**

| Tiêu chí | WebSocket + STOMP (chọn) | SSE | Polling | FCM Push |
|---|---|---|---|---|
| Realtime | ✅ | ✅ | ❌ trễ theo chu kỳ | ✅ |
| Chạy trên Android / iOS / Flutter Web | ✅ (`stomp_dart_client`) | ⚠️ Dio trên Web không stream được | ✅ | ⚠️ cần Firebase project |
| Gửi đích danh 1 user | ✅ `convertAndSendToUser` | Tự quản lý map emitter | — | ✅ |
| Thêm hạ tầng bên ngoài | ❌ | ❌ | ❌ | ✅ Firebase |

> [!NOTE]
> Realtime qua WebSocket chỉ hoạt động khi **app đang mở** (foreground / vừa thu nhỏ). Khi điện thoại khóa màn hình lâu hoặc vuốt tắt app, thông báo vẫn được lưu DB và tự đồng bộ vào mục *Thông báo* ngay khi mở lại app (Step 13); nếu muốn rung/hiện trên màn hình khóa lúc app đã tắt hẳn thì làm thêm FCM ở **Step 15 (tùy chọn)**.

**Tổng hợp các rủi ro đã được xử lý sẵn trong checklist này**

| # | Rủi ro khi đối chiếu hệ thống hiện tại | Giải pháp đã tích hợp vào Checklist |
|---|---|---|
| 1 | `SimpMessagingTemplate` không tự dùng `ObjectMapper` của Spring Boot → lỗi serialize `java.time.Instant` (`createdAt`, `readAt`) và bị `try-catch` nuốt mất | **Step 2.1:** Inject `ObjectMapper` của Spring Boot vào `configureMessageConverters(...)` để xuất chuẩn chuỗi ISO-8601 |
| 2 | `@Bean ThreadPoolTaskScheduler` ghi đè `TaskScheduler` mặc định của `@EnableScheduling`, làm nghẽn `HoldRequestScheduler` & `BookingExpirationScheduler` | **Step 2.1:** Khởi tạo `ThreadPoolTaskScheduler` làm biến nội bộ trong `WebSocketConfig` (kèm `@PreDestroy`), **không** gắn `@Bean` |
| 3 | `JwtAuthenticationFilter` chạy trước `/ws/**` có thể trả `401` nếu request handshake dính header `Authorization` cũ | **Step 4.2:** Override `shouldNotFilter(...)` trong `JwtAuthenticationFilter` bỏ qua `/ws` |
| 4 | Mở Flutter Web qua IP mạng LAN (`192.168.x.x`) hoặc domain thật bị chặn `403 Forbidden` do CORS | **Step 4.4:** Hướng dẫn mở rộng `gym.cors.allowed-origin-patterns` cho IP LAN / domain thật |
| 5 | Unit test dùng mock `NotificationRepository` trả về `null` khi `save(...)` gây `NullPointerException` | **Step 6.2:** Tách biến `notification` trước khi `save` và kiểm tra `notifId != null` trước khi bắn event |
| 6 | `AppConfig.wsUrl` ghi đè cứng `path: '/ws'` làm mất context-path nếu deploy dưới subpath | **Step 9.2:** Nối `/ws` dựa trên `base.path` hiện có |
| 7 | Access Token hết hạn sau 15 phút (`access-expiration-ms: 900000`), sửa header trực tiếp trên `_client` bị `null` hoặc lặp reconnect 5s vô hạn khi refresh thất bại | **Step 10.1 – 10.3:** Giải mã hạn `exp` của JWT trước khi connect để chủ động refresh sớm; truyền map `connectHeaders` có thể cập nhật; gọi `disconnect()` dứt điểm nếu refresh trả `null`; lọc đúng role `MEMBER`/`TRAINER` |
| 8 | Rò rỉ hoặc mất listener khi đổi tài khoản / thu nhỏ app | **Step 12.2 & Step 13.1:** Dùng `ref.listenManual` kết hợp `WidgetsBindingObserver` chuẩn chỉnh |

**Luồng tổng quát**

```mermaid
sequenceDiagram
    participant A as Admin (Web)
    participant S as AdminHoldRequestService
    participant N as NotificationService
    participant DB as MySQL
    participant P as RealtimeNotificationPublisher
    participant B as STOMP Broker (/user/queue/notifications)
    participant M as Mobile App (Member)

    M->>B: CONNECT /ws (Authorization: Bearer JWT còn hạn)
    M->>B: SUBSCRIBE /user/queue/notifications
    A->>S: POST /admin/hold-requests/{id}/reject
    S->>N: sendSystemNotification(member, "Từ chối bảo lưu", ...)
    N->>DB: INSERT notifications
    N-->>P: publishEvent(NotificationCreatedEvent)
    Note over P: @TransactionalEventListener(AFTER_COMMIT)
    P->>B: convertAndSendToUser(accountId, "/queue/notifications", payload ISO-8601)
    B->>M: MESSAGE {notification, unreadCount}
    M->>M: Chèn vào danh sách + tăng badge + hiện SnackBar
```

**Các file sẽ đụng tới**

| Phía | File | Mới / Sửa |
|---|---|---|
| Backend | `pom.xml` | Sửa |
| Backend | `shared/websocket/WebSocketConfig.java` | Mới |
| Backend | `shared/websocket/StompAuthChannelInterceptor.java` | Mới |
| Backend | `shared/security/SecurityConfig.java` | Sửa |
| Backend | `shared/security/JwtAuthenticationFilter.java` | Sửa |
| Backend | `admin/security/AdminSecurityConfig.java` | Kiểm tra |
| Backend | `resources/application.yml` (hoặc `.env`) | Kiểm tra / Sửa CORS |
| Backend | `notification/event/NotificationCreatedEvent.java` | Mới |
| Backend | `notification/realtime/RealtimeNotificationPublisher.java` | Mới |
| Backend | `notification/dto/RealtimeNotificationMessage.java` | Mới |
| Backend | `notification/service/NotificationService.java` | Sửa |
| Mobile | `pubspec.yaml` | Sửa |
| Mobile | `core/config/app_config.dart` | Sửa |
| Mobile | `features/auth/data/auth_remote_data_source.dart` | Sửa nhẹ (public hàm refresh) |
| Mobile | `features/notification/data/notification_socket_client.dart` | Mới |
| Mobile | `features/gym/presentation/providers/gym_providers.dart` | Sửa |
| Mobile | `features/notification/presentation/realtime_notification_listener.dart` | Mới |
| Mobile | `app/app.dart` | Sửa |

---

## PHẦN A — BACKEND (Spring Boot `gym-api`)

## Step 1: Thêm dependency WebSocket

- [x] **1.1 Thêm starter vào `backend/gym-api/pom.xml`** (trong `<dependencies>`):
  ```xml
  <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-websocket</artifactId>
  </dependency>
  ```
- [x] **1.2 Kiểm tra build:**
  ```powershell
  .\mvnw.cmd -f backend/gym-api/pom.xml -q compile
  ```
  - **Guide:** Không cần khai báo version vì đã kế thừa `spring-boot-starter-parent 3.5.x`. Starter này mang theo `spring-messaging` + `spring-websocket` (đã có sẵn simple in-memory broker, không cần RabbitMQ/ActiveMQ).

---

## Step 2: Cấu hình STOMP endpoint, Jackson Converter & Heartbeat — `WebSocketConfig`

- [x] **2.1 Tạo file** `src/main/java/com/gymmanagement/api/shared/websocket/WebSocketConfig.java`:
  ```java
  package com.gymmanagement.api.shared.websocket;

  import com.fasterxml.jackson.databind.ObjectMapper;
  import jakarta.annotation.PreDestroy;
  import java.util.List;
  import org.springframework.beans.factory.annotation.Value;
  import org.springframework.context.annotation.Configuration;
  import org.springframework.messaging.converter.DefaultContentTypeResolver;
  import org.springframework.messaging.converter.MappingJackson2MessageConverter;
  import org.springframework.messaging.converter.MessageConverter;
  import org.springframework.messaging.simp.config.ChannelRegistration;
  import org.springframework.messaging.simp.config.MessageBrokerRegistry;
  import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
  import org.springframework.util.MimeTypeUtils;
  import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
  import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
  import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

  @Configuration
  @EnableWebSocketMessageBroker
  public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

      private final StompAuthChannelInterceptor stompAuthChannelInterceptor;
      private final ObjectMapper objectMapper;
      private final String[] allowedOriginPatterns;
      private final ThreadPoolTaskScheduler heartbeatScheduler;

      public WebSocketConfig(
              StompAuthChannelInterceptor stompAuthChannelInterceptor,
              ObjectMapper objectMapper,
              @Value("${gym.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}")
              String[] allowedOriginPatterns) {
          this.stompAuthChannelInterceptor = stompAuthChannelInterceptor;
          this.objectMapper = objectMapper;
          this.allowedOriginPatterns = allowedOriginPatterns;

          // Khởi tạo scheduler nội bộ (TUYỆT ĐỐI KHÔNG gắn @Bean) để không ghi đè
          // TaskScheduler mặc định của @EnableScheduling (HoldRequestScheduler, BookingExpirationScheduler)
          this.heartbeatScheduler = new ThreadPoolTaskScheduler();
          this.heartbeatScheduler.setPoolSize(1);
          this.heartbeatScheduler.setThreadNamePrefix("ws-heartbeat-");
          this.heartbeatScheduler.initialize();
      }

      @PreDestroy
      public void destroy() {
          this.heartbeatScheduler.shutdown();
      }

      @Override
      public void registerStompEndpoints(StompEndpointRegistry registry) {
          // WebSocket thuần (Flutter stomp_dart_client dùng ws:// trực tiếp, không cần SockJS)
          registry.addEndpoint("/ws")
                  .setAllowedOriginPatterns(allowedOriginPatterns);
      }

      @Override
      public void configureMessageBroker(MessageBrokerRegistry registry) {
          registry.enableSimpleBroker("/queue", "/topic")
                  .setHeartbeatValue(new long[] {10_000, 10_000})
                  .setTaskScheduler(this.heartbeatScheduler);
          registry.setApplicationDestinationPrefixes("/app");
          registry.setUserDestinationPrefix("/user");
      }

      @Override
      public void configureClientInboundChannel(ChannelRegistration registration) {
          registration.interceptors(stompAuthChannelInterceptor);
      }

      @Override
      public boolean configureMessageConverters(List<MessageConverter> messageConverters) {
          // BẮT BUỘC dùng ObjectMapper của Spring Boot (đã có JavaTimeModule + WRITE_DATES_AS_TIMESTAMPS=false)
          // để trường Instant createdAt/readAt trong NotificationResponse xuất thành chuỗi ISO-8601 khớp với Flutter
          DefaultContentTypeResolver resolver = new DefaultContentTypeResolver();
          resolver.setDefaultMimeType(MimeTypeUtils.APPLICATION_JSON);
          MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
          converter.setObjectMapper(this.objectMapper);
          converter.setContentTypeResolver(resolver);
          messageConverters.add(converter);
          return false; // không thêm default converter thiếu JavaTimeModule nữa
      }
  }
  ```
  - **Guide (Giải thích 2 rủi ro lớn đã được chặn tại đây):**
    1. **Chặn lỗi rớt 100% thông báo do `java.time.Instant`:** `NotificationResponse` có `Instant createdAt`, `readAt`. Mặc định Spring WebSocket tự `new MappingJackson2MessageConverter()` riêng (không có `JavaTimeModule`), dẫn đến ném `InvalidDefinitionException` hoặc xuất số timestamp khiến `DateTime.parse(json['createdAt'] as String)` bên Flutter văng lỗi. Hàm `configureMessageConverters` ép STOMP dùng chung `ObjectMapper` của Spring Boot (trả `false` để loại bỏ converter mặc định lỗi).
    2. **Chặn xung đột `@EnableScheduling`:** Hệ thống đang có `HoldRequestScheduler` (cron `0 0 0 * * *`) và `BookingExpirationScheduler` (`fixedDelay = 60000`). Nếu khai báo `@Bean ThreadPoolTaskScheduler`, Spring Boot sẽ tắt bộ lập lịch mặc định và nhét mọi cron job vào chung 1 thread với heartbeat WebSocket. Đặt `heartbeatScheduler` làm field riêng và đóng bằng `@PreDestroy` giúp hai bên hoàn toàn độc lập.

---

## Step 3: Xác thực JWT khi client CONNECT — `StompAuthChannelInterceptor`

- [x] **3.1 Tạo file** `src/main/java/com/gymmanagement/api/shared/websocket/StompAuthChannelInterceptor.java`:
  ```java
  package com.gymmanagement.api.shared.websocket;

  import com.gymmanagement.api.auth.repository.AppUserRepository;
  import com.gymmanagement.api.shared.security.JwtService;
  import java.util.List;
  import org.springframework.messaging.Message;
  import org.springframework.messaging.MessageChannel;
  import org.springframework.messaging.MessagingException;
  import org.springframework.messaging.simp.stomp.StompCommand;
  import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
  import org.springframework.messaging.support.ChannelInterceptor;
  import org.springframework.messaging.support.MessageHeaderAccessor;
  import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
  import org.springframework.security.core.authority.SimpleGrantedAuthority;
  import org.springframework.stereotype.Component;

  @Component
  public class StompAuthChannelInterceptor implements ChannelInterceptor {

      private final JwtService jwtService;
      private final AppUserRepository userRepository;

      public StompAuthChannelInterceptor(JwtService jwtService, AppUserRepository userRepository) {
          this.jwtService = jwtService;
          this.userRepository = userRepository;
      }

      @Override
      public Message<?> preSend(Message<?> message, MessageChannel channel) {
          StompHeaderAccessor accessor =
                  MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
          if (accessor == null) return message;

          if (StompCommand.CONNECT.equals(accessor.getCommand())) {
              String header = accessor.getFirstNativeHeader("Authorization");
              if (header == null || !header.startsWith("Bearer ")) {
                  throw new MessagingException("Thiếu access token");
              }
              try {
                  var claims = jwtService.parseAndValidate(header.substring(7), JwtService.ACCESS_TOKEN);
                  var user = userRepository.findById(jwtService.getUserId(claims))
                          .filter(acc -> acc.isEnabled() && !acc.isLocked())
                          .filter(acc -> acc.getCredentialVersion() == jwtService.getCredentialVersion(claims))
                          .orElseThrow(() -> new MessagingException("Tài khoản không hợp lệ"));
                  // Principal name = accountId -> dùng cho convertAndSendToUser(accountId, ...)
                  accessor.setUser(new UsernamePasswordAuthenticationToken(
                          user.getId().toString(), null,
                          List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
              } catch (io.jsonwebtoken.JwtException ex) {
                  throw new MessagingException("Token không hợp lệ hoặc đã hết hạn");
              }
          }

          if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
              String destination = accessor.getDestination();
              // Chỉ cho phép subscribe kênh riêng của chính mình
              if (accessor.getUser() == null
                      || destination == null
                      || !destination.startsWith("/user/queue/")) {
                  throw new MessagingException("Không được phép đăng ký kênh này");
              }
          }
          return message;
      }
  }
  ```
  - **Guide:**
    - Trình duyệt/Flutter Web **không gửi được header `Authorization` trong bước HTTP handshake** của WebSocket, nên ta xác thực ở **frame STOMP `CONNECT`** (header native) — cách này chạy được trên cả Android, iOS và Web.
    - Tái sử dụng đúng logic của `JwtAuthenticationFilter` (kiểm tra `enabled`, `locked`, `credentialVersion`) → khi user quên mật khẩu/bị khóa, token cũ sẽ không kết nối được.
    - Chặn `SUBSCRIBE` vào `/topic/**` hay kênh khác để user không nghe lén thông báo của người khác.

---

## Step 4: Mở đường dẫn `/ws` trong Spring Security, Filter & CORS

- [x] **4.1 Sửa `shared/security/SecurityConfig.java`** — thêm `/ws/**` vào `securityMatcher` của chain API (Order 1) và `permitAll` cho handshake:
  ```java
  .securityMatcher("/api/**", "/ws/**", "/actuator/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
  ...
  .authorizeHttpRequests(requests -> requests
          .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
          .requestMatchers("/ws/**").permitAll()   // xác thực thật nằm ở STOMP CONNECT (Step 3)
          ...
  ```
- [x] **4.2 Bỏ qua `/ws` trong `shared/security/JwtAuthenticationFilter.java`** — thêm override `shouldNotFilter`:
  ```java
  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
      String path = request.getServletPath();
      return path != null && (path.equals("/ws") || path.startsWith("/ws/"));
  }
  ```
  - **Guide:** Dù `/ws/**` đã `permitAll()`, `JwtAuthenticationFilter` được gắn `addFilterBefore` nên vẫn chạy trên mọi request thuộc `securityMatcher`. Nếu một client hoặc proxy đính kèm header HTTP `Authorization` chứa token cũ vào request nâng cấp WebSocket, filter sẽ trả `401` chặn đứng trước khi tới được STOMP. Bỏ qua `/ws` trong HTTP filter giúp bước bắt tay luôn thông suốt và nhường việc kiểm tra JWT cho `StompAuthChannelInterceptor` (Step 3).
- [x] **4.3 Kiểm tra `admin/security/AdminSecurityConfig.java` (Order 2)**
  - **Guide:** Chain web admin có `.anyRequest().authenticated()` + form login. Vì `/ws/**` đã được chain Order 1 bắt trước (nhờ `securityMatcher`), request handshake sẽ **không** bị redirect `302 → /login`.
- [x] **4.4 Kiểm tra cấu hình Origin (`application.yml` / `.env`) tránh lỗi `403 Forbidden` trên LAN/Web:**
  - **Guide:** Trong `application.yml`, `gym.cors.allowed-origin-patterns` hiện mặc định là `http://localhost:*,http://10.0.2.2:*,http://127.0.0.1:*`.
    - Nếu chạy **Android/iOS native**: không gửi header `Origin` nên hoạt động ngay.
    - Nếu chạy **Flutter Web qua IP mạng LAN** (VD `http://192.168.1.15:5000`) hoặc deploy lên domain thật: trình duyệt có gửi `Origin` nên cần thêm vào `.env` hoặc `application.yml`, ví dụ:
      `GYM_CORS_ALLOWED_ORIGIN_PATTERNS=http://localhost:*,http://10.0.2.2:*,http://127.0.0.1:*,http://192.168.*:*`

---

## Step 5: Tạo DTO payload gửi qua socket — `RealtimeNotificationMessage`

- [x] **5.1 Tạo file** `src/main/java/com/gymmanagement/api/notification/dto/RealtimeNotificationMessage.java`:
  ```java
  package com.gymmanagement.api.notification.dto;

  public record RealtimeNotificationMessage(
          String event,                       // "NOTIFICATION_CREATED"
          NotificationResponse notification,  // giống hệt item của GET /api/v1/notifications
          long unreadCount) {                 // số chưa đọc mới nhất để cập nhật badge
  }
  ```
  - **Guide:** Dùng lại `NotificationResponse` để Mobile parse bằng **đúng** `AppNotification.fromJson` đang có → không phải viết model mới. Kèm `unreadCount` để badge chính xác kể cả khi danh sách local đang thiếu.

---

## Step 6: Phát sự kiện sau khi lưu thông báo — `NotificationCreatedEvent`

- [x] **6.1 Tạo file** `src/main/java/com/gymmanagement/api/notification/event/NotificationCreatedEvent.java`:
  ```java
  package com.gymmanagement.api.notification.event;

  import java.util.UUID;

  public record NotificationCreatedEvent(UUID notificationId, UUID recipientAccountId) {
  }
  ```
- [x] **6.2 Sửa `notification/service/NotificationService.java`** — inject `ApplicationEventPublisher` và publish event an toàn với null trong **cả 2** hàm `send(...)` và `sendSystemNotification(...)`:
  ```java
  private final NotificationRepository repository;
  private final ApplicationEventPublisher eventPublisher;

  public NotificationService(NotificationRepository repository,
                             ApplicationEventPublisher eventPublisher) {
      this.repository = repository;
      this.eventPublisher = eventPublisher;
  }

  @Transactional
  public void send(AppUser recipient, String title, String content, UUID bookingId) {
      Notification notification = new Notification(
              recipient, NotificationType.BOOKING, title, content, "BOOKING", bookingId);
      Notification saved = repository.save(notification);
      publishCreatedEvent(saved != null ? saved : notification, recipient);
  }

  @Transactional
  public void sendSystemNotification(AppUser recipient, String title, String content) {
      Notification notification = new Notification(
              recipient, NotificationType.SYSTEM, title, content, "SYSTEM", null);
      Notification saved = repository.save(notification);
      publishCreatedEvent(saved != null ? saved : notification, recipient);
  }

  private void publishCreatedEvent(Notification notification, AppUser recipient) {
      if (notification.getId() != null && recipient != null && recipient.getId() != null) {
          eventPublisher.publishEvent(
                  new NotificationCreatedEvent(notification.getId(), recipient.getId()));
      }
  }
  ```
  - **Guide:**
    - **Không** gọi WebSocket trực tiếp trong `NotificationService`: nếu transaction của nghiệp vụ (VD `rejectRequest`) bị rollback sau đó thì app đã nhận thông báo "ma". Dùng event + `AFTER_COMMIT` (Step 7) để chỉ đẩy khi dữ liệu đã chắc chắn lưu vào MySQL.
    - Tách hàm `publishCreatedEvent` có kiểm tra `saved != null` và `getId() != null` để khi viết Unit Test với Mockito (`mock(NotificationRepository.class)` chưa stub hàm `save` trả về `null`, hoặc entity trong bộ nhớ chưa sinh UUID) **không bao giờ bị `NullPointerException`**.
    - Mọi nơi đang gọi `send(...)` / `sendSystemNotification(...)` (Admin duyệt/từ chối bảo lưu, `HoldRequestScheduler`, `BookingService`, `BookingExpirationScheduler`, `MemberSubscriptionService`, `PaymentService`) **tự động** có realtime mà không phải sửa từng service.

---

## Step 7: Đẩy thông báo qua STOMP sau khi commit — `RealtimeNotificationPublisher`

- [x] **7.1 Tạo file** `src/main/java/com/gymmanagement/api/notification/realtime/RealtimeNotificationPublisher.java`:
  ```java
  package com.gymmanagement.api.notification.realtime;

  import com.gymmanagement.api.notification.dto.NotificationResponse;
  import com.gymmanagement.api.notification.dto.RealtimeNotificationMessage;
  import com.gymmanagement.api.notification.event.NotificationCreatedEvent;
  import com.gymmanagement.api.notification.repository.NotificationRepository;
  import org.slf4j.Logger;
  import org.slf4j.LoggerFactory;
  import org.springframework.messaging.simp.SimpMessagingTemplate;
  import org.springframework.stereotype.Component;
  import org.springframework.transaction.annotation.Propagation;
  import org.springframework.transaction.annotation.Transactional;
  import org.springframework.transaction.event.TransactionPhase;
  import org.springframework.transaction.event.TransactionalEventListener;

  @Component
  public class RealtimeNotificationPublisher {
      private static final Logger log = LoggerFactory.getLogger(RealtimeNotificationPublisher.class);
      public static final String USER_QUEUE = "/queue/notifications";

      private final SimpMessagingTemplate messagingTemplate;
      private final NotificationRepository repository;

      public RealtimeNotificationPublisher(SimpMessagingTemplate messagingTemplate,
                                           NotificationRepository repository) {
          this.messagingTemplate = messagingTemplate;
          this.repository = repository;
      }

      @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
      @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
      public void onNotificationCreated(NotificationCreatedEvent event) {
          try {
              repository.findById(event.notificationId()).ifPresent(notification -> {
                  long unread = repository.countByRecipientIdAndReadFalse(event.recipientAccountId());
                  messagingTemplate.convertAndSendToUser(
                          event.recipientAccountId().toString(),
                          USER_QUEUE,
                          new RealtimeNotificationMessage(
                                  "NOTIFICATION_CREATED",
                                  NotificationResponse.from(notification),
                                  unread));
              });
          } catch (Exception ex) {
              // Không được làm hỏng nghiệp vụ chính: thông báo vẫn nằm trong DB, app sẽ thấy khi đồng bộ lại
              log.warn("Không gửi được thông báo realtime {}: {}", event.notificationId(), ex.getMessage(), ex);
          }
      }
  }
  ```
  - **Guide:**
    - `AFTER_COMMIT`: chỉ chạy khi transaction nghiệp vụ commit thành công.
    - `REQUIRES_NEW` + `readOnly`: transaction cũ đã kết thúc nên phải mở transaction mới để đọc lại `Notification` (tránh `LazyInitializationException`).
    - Ghi log kèm `ex` (stack trace) ở `log.warn` để nếu có bất kỳ lỗi serialize/broker nào khi dev đều nhìn thấy ngay nguyên nhân trong console.
    - *Lưu ý mở rộng:* Hiện tại Web Admin và REST API nằm chung 1 tiến trình Spring Boot nên in-memory broker chuyển tiếp tức thời. Nếu sau này hệ thống chạy nhiều instance backend song song sau Load Balancer, chỉ cần đổi `enableSimpleBroker` sang STOMP Broker Relay (RabbitMQ) hoặc phát qua Redis Pub/Sub.

---

## Step 8: Kiểm thử backend

- [x] **8.1 Unit test publisher** (`src/test/java/com/gymmanagement/api/notification/RealtimeNotificationTest.java`)
  - **Guide:** Mock `SimpMessagingTemplate` + `NotificationRepository`, gọi `onNotificationCreated(event)` và `verify(messagingTemplate).convertAndSendToUser(eq(accountId.toString()), eq("/queue/notifications"), argThat(msg -> msg.unreadCount() == 3))`. Ngoài ra test thêm serialize `RealtimeNotificationMessage` bằng `ObjectMapper` của Spring để chắc chắn `createdAt` ra chuỗi ISO-8601 (`"2026-..."`), không phải số epoch.
- [x] **8.2 Unit test interceptor** — CONNECT thiếu token → ném `MessagingException`; token hợp lệ → `accessor.getUser().getName()` = accountId; SUBSCRIBE `/topic/abc` → bị chặn.
- [ ] **8.3 Kiểm thử thủ công bằng công cụ STOMP**
  1. Chạy backend, đăng nhập Member bằng `POST /api/v1/auth/login` lấy `accessToken`.
  2. Dùng một STOMP client kết nối `ws://localhost:8081/ws`, header CONNECT `Authorization: Bearer <accessToken>`, SUBSCRIBE `/user/queue/notifications`.
  3. Admin vào web `/admin/hold-requests` → **Từ chối** đơn của Member đó.
  4. Kỳ vọng client nhận ngay message với `createdAt` dạng chuỗi ISO-8601:
     ```json
     {
       "event": "NOTIFICATION_CREATED",
       "notification": {
         "id": "...",
         "type": "SYSTEM",
         "title": "Từ chối bảo lưu",
         "content": "Yêu cầu bảo lưu bị từ chối. Lý do: ...",
         "read": false,
         "createdAt": "2026-11-27T16:00:00Z"
       },
       "unreadCount": 1
     }
     ```
- [x] **8.4 Chạy lại test cũ:** `.\mvnw.cmd -f backend/gym-api/pom.xml test -Dtest=HoldRequestLifecycleTest`

---

## PHẦN B — MOBILE APP (Flutter `mobile-app`)

## Step 9: Thêm thư viện STOMP & URL WebSocket an toàn subpath

- [x] **9.1 Thêm package:**
  ```powershell
  cd mobile-app
  flutter pub add stomp_dart_client
  ```
  - **Guide:** `stomp_dart_client` hỗ trợ Android, iOS và Web (dùng `WebSocketChannel` bên dưới), có sẵn auto-reconnect và heartbeat.
- [x] **9.2 Bổ sung `wsUrl` vào `lib/core/config/app_config.dart`:**
  ```dart
  static String get wsUrl {
    final base = Uri.parse(apiBaseUrl);
    final scheme = base.scheme == 'https' ? 'wss' : 'ws';
    final cleanBasePath = base.path.endsWith('/')
        ? base.path.substring(0, base.path.length - 1)
        : base.path;
    return base.replace(scheme: scheme, path: '$cleanBasePath/ws').toString();
  }
  ```
  - **Guide:** Giữ lại `base.path` trước khi nối `/ws` để vừa chạy đúng với `http://10.0.2.2:8081` (`ws://10.0.2.2:8081/ws`), `http://localhost:8081`, vừa không bị mất context-path nếu sau này deploy dưới đường dẫn con (VD `https://domain.com/gym` → `wss://domain.com/gym/ws`).
- [x] **9.3 Android Manifest:** `android/app/src/main/AndroidManifest.xml` hiện đã có sẵn `android:usesCleartextTraffic="true"` và quyền `INTERNET`, không cần sửa thêm. (Lưu ý: nếu deploy qua Nginx/Cloudflare ở production thì cấu hình proxy cho phép header `Upgrade: websocket` và `Connection: upgrade`).

---

## Step 10: Xử lý hết hạn JWT 15 phút & tạo `NotificationSocketClient`

- [x] **10.1 Công khai hàm làm mới token trong `lib/features/auth/data/auth_remote_data_source.dart`:**
  - **Guide:** Đổi tên hàm `_refreshAccessToken()` (dòng ~145) thành `refreshAccessToken()` (bỏ dấu `_` để gọi được từ `NotificationSocketClient`), và cập nhật chỗ gọi bên trong `_refreshOnUnauthorized` từ `_refreshAccessToken()` → `refreshAccessToken()`. Giữ nguyên cơ chế khóa `_refreshCompleter` bên trong để nếu cả Dio và WebSocket cùng gọi refresh một lúc thì chỉ gửi đúng **1 request** `/api/v1/auth/refresh` lên server (tránh lỗi token rotation thu hồi nhầm refresh token!).
- [x] **10.2 Tạo file** `lib/features/notification/data/notification_socket_client.dart`:
  ```dart
  import 'dart:async';
  import 'dart:convert';

  import 'package:stomp_dart_client/stomp_dart_client.dart';

  import '../../../core/config/app_config.dart';
  import '../../gym/domain/gym_models.dart';

  class RealtimeNotificationEvent {
    const RealtimeNotificationEvent(this.notification, this.unreadCount);
    final AppNotification notification;
    final int unreadCount;
  }

  class NotificationSocketClient {
    NotificationSocketClient({
      required this.readAccessToken,
      required this.refreshAccessToken,
    });

    final Future<String?> Function() readAccessToken;
    final Future<String?> Function() refreshAccessToken;

    StompClient? _client;
    final _events = StreamController<RealtimeNotificationEvent>.broadcast();
    final _reconnected = StreamController<void>.broadcast();
    bool _connectedOnce = false;
    bool _connecting = false;

    Stream<RealtimeNotificationEvent> get events => _events.stream;
    Stream<void> get reconnected => _reconnected.stream;

    /// Lấy token còn hạn (nếu sắp hết hạn trong 30s hoặc đã hết hạn thì chủ động refresh trước).
    Future<String?> _ensureFreshToken() async {
      var token = await readAccessToken();
      if (token == null) return null;
      if (_isJwtExpiredOrExpiringSoon(token)) {
        token = await refreshAccessToken();
      }
      return token;
    }

    bool _isJwtExpiredOrExpiringSoon(String jwt) {
      try {
        final parts = jwt.split('.');
        if (parts.length != 3) return true;
        final payload = utf8.decode(base64Url.decode(base64Url.normalize(parts[1])));
        final map = jsonDecode(payload) as Map<String, dynamic>;
        final exp = (map['exp'] as num?)?.toInt();
        if (exp == null) return true;
        final nowSeconds = DateTime.now().millisecondsSinceEpoch ~/ 1000;
        return exp - nowSeconds <= 30;
      } catch (_) {
        return true;
      }
    }

    Future<void> connect() async {
      if (_connecting) return;
      _connecting = true;
      try {
        await disconnect();
        final initialToken = await _ensureFreshToken();
        if (initialToken == null) return;

        // Giữ tham chiếu trực tiếp tới Map headers để cập nhật an toàn trong mọi lần auto-reconnect
        final connectHeaders = <String, String>{
          'Authorization': 'Bearer $initialToken',
        };

        _client = StompClient(
          config: StompConfig(
            url: AppConfig.wsUrl,
            stompConnectHeaders: connectHeaders,
            heartbeatIncoming: const Duration(seconds: 10),
            heartbeatOutgoing: const Duration(seconds: 10),
            reconnectDelay: const Duration(seconds: 5),
            beforeConnect: () async {
              final fresh = await _ensureFreshToken();
              if (fresh == null) {
                // Refresh token cũng đã hết hạn/bị thu hồi -> ngắt hẳn để KHÔNG lặp reconnect 5s vô hạn
                await disconnect();
                return;
              }
              connectHeaders['Authorization'] = 'Bearer $fresh';
            },
            onConnect: _onConnect,
            onStompError: (frame) async {
              // Server từ chối CONNECT -> dừng client cũ trước, thử refresh 1 lần rồi kết nối lại
              await disconnect();
              final refreshed = await refreshAccessToken();
              if (refreshed != null) {
                await connect();
              }
            },
            onWebSocketError: (_) {},
          ),
        )..activate();
      } finally {
        _connecting = false;
      }
    }

    void _onConnect(StompFrame _) {
      if (_connectedOnce) _reconnected.add(null);
      _connectedOnce = true;
      _client?.subscribe(
        destination: '/user/queue/notifications',
        callback: (frame) {
          if (frame.body == null) return;
          try {
            final json = jsonDecode(frame.body!) as Map<String, dynamic>;
            if (json['event'] != 'NOTIFICATION_CREATED') return;
            _events.add(RealtimeNotificationEvent(
              AppNotification.fromJson(json['notification'] as Map<String, dynamic>),
              (json['unreadCount'] as num).toInt(),
            ));
          } catch (_) {
            // Bỏ qua gói tin sai định dạng để không làm đứt stream
          }
        },
      );
    }

    Future<void> disconnect() async {
      final existing = _client;
      _client = null;
      _connectedOnce = false;
      existing?.deactivate();
    }

    void dispose() {
      disconnect();
      _events.close();
      _reconnected.close();
    }
  }
  ```
  - **Guide (Giải quyết triệt để rủi ro mất kết nối sau 15 phút):**
    - Trong `application.yml`, Access Token chỉ sống **15 phút**. Nếu người dùng mở app để yên không bấm gì, Dio không gọi HTTP nên token trong storage bị hết hạn. Hàm `_ensureFreshToken()` giải mã phần payload của JWT kiểm tra `exp`: nếu còn ≤ 30 giây hoặc đã hết hạn thì chủ động gọi `refreshAccessToken()` lấy token mới trước khi gửi frame `CONNECT`.
    - Thay vì sửa `_client?.config.stompConnectHeaders` (có thể `null` ở lần đầu), ta giữ biến cục bộ `connectHeaders` truyền thẳng vào `StompConfig` để mọi lần `beforeConnect` cập nhật trực tiếp vào cùng một Map.
    - Nếu cả Refresh Token cũng hết hạn/bị thu hồi (`fresh == null` hoặc `refreshed == null`), gọi `await disconnect()` ngay lập tức để dừng `StompClient`, tránh việc bắn request lỗi lên `/ws` mỗi 5 giây vô hạn.

- [x] **10.3 Tạo provider cho socket** (đặt cùng file hoặc file provider riêng):
  ```dart
  final notificationSocketProvider = Provider<NotificationSocketClient>((ref) {
    final storage = ref.watch(authTokenStorageProvider);
    final remote = ref.watch(authRemoteDataSourceProvider);
    final client = NotificationSocketClient(
      readAccessToken: storage.readAccessToken,
      refreshAccessToken: remote.refreshAccessToken,
    );
    // Chỉ kết nối cho MEMBER và TRAINER đã đăng nhập & đã đổi mật khẩu tạm
    ref.listen(authProvider, (_, next) {
      final auth = next.value;
      final role = auth?.session?.user.role;
      final supportedRole = role == UserRole.member || role == UserRole.trainer;
      if (auth != null &&
          auth.isAuthenticated &&
          !auth.mustChangePassword &&
          supportedRole) {
        client.connect();
      } else {
        client.disconnect();
      }
    }, fireImmediately: true);
    ref.onDispose(client.dispose);
    return client;
  });
  ```
  - **Guide:** API `/api/v1/notifications` ở Backend chỉ mở cho `MEMBER` và `TRAINER` (`@PreAuthorize("hasAnyRole('MEMBER','TRAINER')")`), nên lọc `supportedRole` giúp tránh lỗi `403` nếu tài khoản role khác đăng nhập thử.

---

## Step 11: Đổi `notificationsProvider` sang Notifier có thể cập nhật realtime

- [x] **11.1 Sửa `lib/features/gym/presentation/providers/gym_providers.dart`** — thay `FutureProvider` bằng `AsyncNotifierProvider`:
  ```dart
  final notificationsProvider =
      AsyncNotifierProvider<NotificationsController, List<AppNotification>>(
    NotificationsController.new,
  );

  class NotificationsController extends AsyncNotifier<List<AppNotification>> {
    @override
    Future<List<AppNotification>> build() async {
      final repository = ref.watch(gymRepositoryProvider);
      final socket = ref.watch(notificationSocketProvider);
      final pendingRealtime = <AppNotification>[];

      final sub = socket.events.listen((event) {
        final current = state.value;
        if (current == null) {
          // Trường hợp thông báo tới đúng lúc đang tải danh sách ban đầu từ REST
          if (!pendingRealtime.any((n) => n.id == event.notification.id)) {
            pendingRealtime.insert(0, event.notification);
          }
          return;
        }
        if (current.any((n) => n.id == event.notification.id)) return; // chống trùng
        state = AsyncData([event.notification, ...current]);
      });
      final resync = socket.reconnected.listen((_) => ref.invalidateSelf());
      ref.onDispose(() {
        sub.cancel();
        resync.cancel();
      });

      final fetched = await repository.notifications();
      final missing = pendingRealtime
          .where((rt) => !fetched.any((item) => item.id == rt.id))
          .toList();
      return [...missing, ...fetched];
    }
  }
  ```
  - **Guide:**
    - Dữ liệu ban đầu vẫn lấy qua REST `GET /api/v1/notifications`, sau đó mỗi event socket **chèn lên đầu** danh sách → màn *Thông báo* và badge trang chủ (`home_page.dart` dòng ~259 đang `watch(notificationsProvider)` đếm `!item.read`) **tự cập nhật**, không cần sửa logic đếm.
    - Hàng đợi tạm `pendingRealtime` xử lý luôn race-condition hiếm gặp khi thông báo socket tới đúng tích tắc `await repository.notifications()` đang chạy (khi người dùng vừa bấm đánh dấu đã đọc gây `ref.invalidate(notificationsProvider)`).
    - Khi socket kết nối lại sau rớt mạng → `invalidateSelf()` gọi lại REST để lấy những thông báo bị lỡ.

---

## Step 12 & Step 13: Hiện banner trong app & đồng bộ khi quay lại foreground — `RealtimeNotificationListener`

- [x] **12.1 Thêm `scaffoldMessengerKey` toàn cục trong `lib/app/app.dart`:**
  ```dart
  final GlobalKey<ScaffoldMessengerState> globalMessengerKey =
      GlobalKey<ScaffoldMessengerState>();
  ...
  MaterialApp(
    navigatorKey: globalNavigatorKey,
    scaffoldMessengerKey: globalMessengerKey,
    ...
  ```
- [x] **12.2 Tạo file** `lib/features/notification/presentation/realtime_notification_listener.dart` (tích hợp luôn lắng nghe vòng đời app ở Step 13):
  ```dart
  import 'dart:async';

  import 'package:flutter/material.dart';
  import 'package:flutter_riverpod/flutter_riverpod.dart';

  import '../../../app/app.dart';
  import '../../gym/presentation/pages/notifications_page.dart';
  import '../../gym/presentation/providers/gym_providers.dart';
  import '../data/notification_socket_client.dart';

  class RealtimeNotificationListener extends ConsumerStatefulWidget {
    const RealtimeNotificationListener({super.key, required this.child});
    final Widget child;

    @override
    ConsumerState<RealtimeNotificationListener> createState() =>
        _RealtimeNotificationListenerState();
  }

  class _RealtimeNotificationListenerState
      extends ConsumerState<RealtimeNotificationListener>
      with WidgetsBindingObserver {
    StreamSubscription<RealtimeNotificationEvent>? _eventSub;
    ProviderSubscription<NotificationSocketClient>? _providerSub;

    @override
    void initState() {
      super.initState();
      WidgetsBinding.instance.addObserver(this);
      // Dùng listenManual để nếu notificationSocketProvider từng được tạo mới thì tự gắn lại stream
      _providerSub = ref.listenManual<NotificationSocketClient>(
        notificationSocketProvider,
        (_, socket) {
          _eventSub?.cancel();
          _eventSub = socket.events.listen(_showBanner);
        },
        fireImmediately: true,
      );
    }

    void _showBanner(RealtimeNotificationEvent event) {
      globalMessengerKey.currentState
        ?..hideCurrentSnackBar()
        ..showSnackBar(
          SnackBar(
            behavior: SnackBarBehavior.floating,
            duration: const Duration(seconds: 5),
            content: Text(
              '${event.notification.title}\n${event.notification.content}',
              maxLines: 3,
              overflow: TextOverflow.ellipsis,
            ),
            action: SnackBarAction(
              label: 'Xem',
              onPressed: () => globalNavigatorKey.currentState?.push(
                MaterialPageRoute<void>(
                  builder: (_) => const NotificationsPage(),
                ),
              ),
            ),
          ),
        );
    }

    @override
    void didChangeAppLifecycleState(AppLifecycleState state) {
      if (state == AppLifecycleState.resumed) {
        // Khi mở lại app từ nền (OS có thể đã đóng socket): kết nối lại & tải lại REST 1 lần
        ref.read(notificationSocketProvider).connect();
        ref.invalidate(notificationsProvider);
      }
    }

    @override
    void dispose() {
      WidgetsBinding.instance.removeObserver(this);
      _eventSub?.cancel();
      _providerSub?.close();
      super.dispose();
    }

    @override
    Widget build(BuildContext context) => widget.child;
  }
  ```
- [x] **12.3 Bọc `HomePage` trong `lib/app/app.dart`:**
  ```dart
  return const RealtimeNotificationListener(child: HomePage());
  ```
  - **Guide:**
    - Chỉ bọc `HomePage` (sau khi đã đăng nhập & đã đổi mật khẩu) → màn `LoginPage`/`ChangePasswordPage` không bị hiện banner.
    - Dùng `ref.listenManual(..., fireImmediately: true)` thay vì `ref.read(...)` cứng một lần trong `initState()` để đảm bảo dù provider có khởi tạo lại thì listener vẫn luôn gắn vào đúng instance socket mới nhất.
    - Đăng ký `WidgetsBindingObserver` đầy đủ (`addObserver` / `removeObserver`) để khi điện thoại mở khóa quay lại app (`AppLifecycleState.resumed`), app tự nối lại socket và gọi REST đồng bộ mọi thông báo phát sinh lúc máy khóa màn hình.

---

## Step 14: Kiểm thử end-to-end

- [ ] **14.1 Từ chối bảo lưu:** Member mở app ở trang chủ → Admin từ chối đơn trên web → trong ~1 giây: SnackBar *"Từ chối bảo lưu – Yêu cầu bảo lưu bị từ chối. Lý do: ..."* hiện lên, badge chuông tăng +1, mở mục *Thông báo* thấy item mới ở đầu danh sách (chấm xanh chưa đọc) — **không cần kéo làm mới**.
- [ ] **14.2 Duyệt bảo lưu:** tương tự, nội dung *"…Gói tập vẫn hoạt động bình thường đến hết ngày …"*.
- [ ] **14.3 Scheduler:** chỉnh `requested_start_date = CURRENT_DATE`, restart backend khi app Member đang mở → nhận realtime *"Bắt đầu bảo lưu"* (sau khi app tự reconnect). Kiểm tra thêm `BookingExpirationScheduler` vẫn chạy mỗi 60 giây bình thường (không bị xung đột scheduler).
- [ ] **14.4 Đúng người nhận:** đăng nhập Member A trên emulator, Member B trên Chrome → từ chối đơn của A → chỉ A nhận.
- [ ] **14.5 Token hết hạn (> 15 phút):** để app mở yên > 15 phút (hoặc hạ tạm `access-expiration-ms: 20000` khi test), ngắt/bật mạng rồi từ chối đơn → app tự gọi `/api/v1/auth/refresh` trước khi `CONNECT` lại và vẫn nhận được thông báo.
- [ ] **14.6 Mất mạng / Khóa màn hình:** tắt Wi-Fi emulator (hoặc đưa app xuống nền), Admin từ chối đơn, sau đó bật lại mạng / mở lại app → danh sách tự đồng bộ có thông báo mới.
- [ ] **14.7 Logout:** đăng xuất rồi đăng nhập tài khoản khác → không còn nhận thông báo của tài khoản cũ; khi hết hạn cả refresh token thì socket tự ngắt, không lặp kết nối 5s vô hạn.
- [x] **14.8 Chạy test Flutter:** `cd mobile-app; flutter analyze; flutter test`.

---

## Step 15 (Tùy chọn): Thông báo đẩy khi app đã tắt hẳn — Firebase Cloud Messaging

> [!IMPORTANT]
> WebSocket không đánh thức được điện thoại khi app đã bị vuốt tắt hẳn. Nếu muốn thông báo rung/hiện trên **màn hình khóa / thanh thông báo hệ thống**, làm thêm FCM. Phần này độc lập với các step trên.

- [ ] **15.1** Tạo Firebase project, thêm app Android/iOS, tải `google-services.json` / `GoogleService-Info.plist`; thêm `firebase_core`, `firebase_messaging` vào Flutter.
- [ ] **15.2** Backend: tạo bảng `device_tokens (account_id, token, platform, updated_at)` + API `POST /api/v1/notifications/device-token` để app gửi FCM token sau đăng nhập; xóa token khi logout.
- [ ] **15.3** Backend: thêm `firebase-admin` vào `pom.xml`; trong `RealtimeNotificationPublisher.onNotificationCreated(...)` sau khi gửi STOMP thì gọi thêm `FirebaseMessaging.getInstance().sendEachForMulticast(...)` tới các token của user.
- [ ] **15.4** Mobile: khi người dùng bấm vào push → mở `NotificationsPage`; khi app đang foreground thì bỏ qua push (đã có SnackBar từ WebSocket) để tránh hiện 2 lần.

---

## Step 16: Hoàn tất

- [x] `.\mvnw.cmd -f backend/gym-api/pom.xml test` pass toàn bộ các test liên quan (`HoldRequestLifecycleTest` 10/10, `RealtimeNotificationTest` 4/4).
- [x] `flutter analyze` không có lỗi mới & `flutter test` pass toàn bộ (7/7 tests, bao gồm `realtime_notification_test.dart`).
- [ ] Cập nhật README/tài liệu: endpoint `ws://<host>:8081/ws`, kênh `/user/queue/notifications`, header CONNECT `Authorization: Bearer <accessToken>`.
- [ ] Commit: `feat(notification): đẩy thông báo realtime qua WebSocket STOMP`
