# Checklist & Hướng dẫn thực hiện (Giai đoạn 2): Tối ưu Chuyên sâu Độ trễ Chuyển Tab trên Cloud MySQL (< 100ms)

Tài liệu này cung cấp lộ trình thực hiện từng bước (**step-by-step**) kèm hướng dẫn kỹ thuật (**Guide**) cho **Giai đoạn 2**, giải quyết triệt để hiện tượng chờ **0.5s – 1.0s** khi chuyển tab trên Web Admin (đặc biệt tại hai màn hình **Xem lịch PT** và **Xem đánh giá PT**).

---

## 0. Giải phẫu Nguyên nhân 0.5s – 1.0s & Mục tiêu Giai đoạn 2

### Vì sao sau Giai đoạn 1 (còn 3–4 câu SQL) chuyển tab vẫn mất 0.5s – 1.0s?

Hệ thống đang kết nối tới **Aiven Cloud MySQL qua Internet có mã hóa SSL (`*.aivencloud.com`, `MYSQL_SSL_MODE=REQUIRED`)**. Khác với MySQL chạy `localhost` (< 1ms), mỗi chuyến gói tin đi-về (1 Network Round-Trip / RTT) tới Cloud DB tốn khoảng **60ms – 100ms**. Khi bấm vào **Lịch PT** hoặc **Đánh giá PT**, 4 điểm nghẽn tầng sâu dưới đây đang cộng dồn thành **600ms – 1000ms**:

| Điểm nghẽn hiện tại | Phân tích kỹ thuật chi tiết | Giải pháp Giai đoạn 2 (Căn cơ & Lâu dài) |
|---|---|---|
| **1. Tốn 10–13 vòng mạng (RTT) tới Aiven cho 1 cú click (~450–650ms)** | 1 cú click mở **3 Transaction nối tiếp**: (1) `PortalAccountGuard` query `app_users`, (2) `findTrainers()` chạy 2 câu SQL (gồm cả `GROUP BY reviews` tính sao dù ô `<select>` không dùng điểm sao!), (3) Query Lịch/Đánh giá. Đặc biệt, `mysql-connector-j` mặc định bắn thêm `SET SESSION TRANSACTION READ ONLY`, `SET autocommit=0`, `COMMIT`, `SET SESSION TRANSACTION READ WRITE` qua mạng ở **mỗi** Transaction! | - Bật cờ `useLocalSessionState`, `useLocalTransactionState`, `elideSetAutoCommits` cắt sạch gói lệnh `SET` thừa.<br>- Dùng `AdminLookupCache` (RAM TTL ngắn + xóa tức thì khi có thay đổi) cho `PortalAccountGuard` và ô lọc `TrainerOption` $\rightarrow$ **cắt từ ~12 RTT xuống đúng 1 RTT duy nhất (~70ms)**! |
| **2. Câu SQL Lịch PT & Đánh giá PT đang `JOIN` thừa bảng & kéo cột `TEXT` nặng (~100–180ms)** | - **Lịch PT:** `@EntityGraph` đang `JOIN` **7 bảng** (thừa 3 bảng `member.account`, `subscription`, `availability`) và tải **70+ cột** (kèm các cột `TEXT` như `biography`, `notes`, `member_notes`).<br>- **Đánh giá PT:** `buildSpecification` gọi `root.join("booking")` vô điều kiện gây **nhân đôi `JOIN bookings`**, thiếu Index trên `reviews.created_at`, và tải 55+ cột Entity. | - Chuyển cả hai sang **Slim DTO Projection** (`ScheduleBookingRow` 12 cột & `CriteriaBuilder.construct` 9 cột), bỏ toàn bộ bảng thừa và cột `TEXT`, không tốn CPU khởi tạo Hibernate Entity Proxy.<br>- Thêm `@Index` trên `reviews(created_at)` và `reviews(rating_stars, created_at)`. |
| **3. Tắt Thymeleaf Cache ở profile `dev` & Chặn Browser Cache cho CSS/Logo (~80–150ms)** | - `application-dev.yml` để `thymeleaf.cache: false` bắt server đọc ổ cứng và parse lại 500 dòng `schedule/index.html` mỗi lần bấm.<br>- Spring Security gắn `Cache-Control: no-store` lên cả `/css/app.css` và `/images/pulsefit-logo.png`, bắt trình duyệt tải lại CSS ở mọi lần đổi tab. | - Bật `thymeleaf.cache: true` mặc định cho cả `dev` (vẫn tắt được qua biến môi trường khi sửa giao diện).<br>- Cấp `Cache-Control: public, max-age=7d` cho tài nguyên tĩnh (`/css/**`, `/images/**`, `/uploads/**`) $\rightarrow$ trình duyệt nạp CSS/Logo từ RAM trong **0ms**. |
| **4. Ảnh Avatar ngoài Internet (`images.unsplash.com`) chặn vòng xoay tải trang** | Dữ liệu PT/Hội viên có avatar trỏ ra link ngoài (`unsplash.com`). Thẻ `<img>` trên Lịch PT & Đánh giá PT chưa có `loading="lazy"` làm tab trình duyệt tiếp tục xoay chờ tải ảnh quốc tế. | Gắn `loading="lazy" decoding="async"` cho toàn bộ thẻ `<img>` avatar + thêm hiệu ứng phản hồi tức thì khi nhấn menu Sidebar. |

### Các rủi ro kỹ thuật đã được xử lý sẵn trong Checklist Giai đoạn 2

| # | Rủi ro kỹ thuật | Cách phòng tránh đã tích hợp vào Checklist |
|---|---|---|
| 1 | Dùng bộ đệm RAM (`AdminLookupCache`) gây hiển thị dữ liệu cũ khi Admin vừa thêm/sửa PT hoặc vừa khóa tài khoản / đổi mật khẩu | **Step 2.1 – 2.3:** Chỉ cache danh mục tra cứu tĩnh (TTL 30s–60s) và **gọi `evict` xóa cache ngay lập tức** tại mọi hàm ghi (`create`, `update`, `updateActiveStatus`, `changePassword`, `resetPassword`, `updateLockedStatus`). Dữ liệu Lịch PT & Đánh giá PT vẫn luôn đọc trực tiếp từ MySQL 100% thời gian thực! |
| 2 | Thay đổi constructor `PortalAccountGuard` làm hỏng các `@WebMvcTest` chỉ `@Import(PortalAccountGuard.class)` mà không quét package `shared` | **Step 2.3:** Dùng `ObjectProvider<AdminLookupCache>` (hoặc giữ song song constructor 1 tham số), tự động fallback mượt mà khi chạy `@WebMvcTest` |
| 3 | Viết JPQL `select new OuterClass$InnerRecord(...)` với ký tự `$` dễ gây lỗi phân tích cú pháp HQL trên Hibernate 6 | **Step 2.2 & Step 3.1:** Tách `TrainerOption` và `ScheduleBookingRow` thành **top-level public record** độc lập để HQL Parser của Hibernate 6 nhận diện chuẩn 100% |
| 4 | Đổi phương thức truy vấn trong `ScheduleService` làm gãy unit test `ScheduleServiceTest` (đang dùng Mockito strict stubbing) | **Step 3.4 & Step 6.2:** Cập nhật đồng bộ `ScheduleServiceTest` và `ScheduleManagementTest` ngay cùng bước sửa Service/Controller |
| 5 | Thêm tham số URL của MySQL (`useLocalSessionState...`) làm hỏng kết nối H2 khi chạy test | **Step 1.1:** Chỉ gắn tham số vào chuỗi mẫu `jdbc:mysql://...` trong `application.yml`; các bài test dùng `jdbc:h2:mem:...` hoàn toàn độc lập |
| 6 | Bật cache cho tài nguyên tĩnh vô tình làm trình duyệt cache nhầm các trang HTML động chứa thông tin nhạy cảm | **Step 1.1 & 1.2:** Chỉ cấu hình `Cache-Control` trên `spring.web.resources` (áp dụng riêng cho static handlers `/css/**`, `/js/**`, `/images/**`, `/uploads/**`). Mọi route HTML `/admin/**` và `/staff/**` vẫn giữ nguyên `Cache-Control: no-cache, no-store` của Spring Security! |

### Luồng chuyển tab mới sau Giai đoạn 2

```mermaid
sequenceDiagram
    participant Browser as Admin (Chrome / Edge)
    participant Guard as PortalAccountGuard
    participant Cache as AdminLookupCache (JVM RAM)
    participant Web as Schedule / Review Controller
    participant Svc as ScheduleService / TrainerReviewService
    participant Aiven as Aiven Cloud MySQL (SSL Keep-Alive)

    Browser->>Guard: 1. Click tab "/admin/schedule" hoặc "/admin/trainer-reviews"
    Guard->>Cache: Kiểm tra phiên tài khoản (TTL 30s, auto-evict khi khóa/đổi MK)
    Cache-->>Guard: Hợp lệ trong 0ms (0 RTT sang Aiven)
    Guard->>Web: Đi thẳng vào Controller
    Web->>Cache: Lấy danh sách dropdown PT (findTrainerOptions - TTL 60s)
    Cache-->>Web: Trả danh sách tên & mã PT trong 0ms (0 RTT sang Aiven)
    Web->>Svc: Truy vấn dữ liệu chính (Lịch PT / Đánh giá PT)
    Svc->>Aiven: ĐÚNG 1 CÂU SQL SLIM PROJECTION (9-12 cột mỏng, không gửi SET thừa)
    Aiven-->>Svc: Trả gói dữ liệu nhẹ trong ~60-80ms (1 RTT duy nhất)
    Svc-->>Web: DTO kết quả
    Web-->>Browser: Render HTML từ Thymeleaf RAM Cache (< 2ms) + CSS/Logo từ Browser Cache (0ms)
```

### Danh sách các file sẽ tác động

| Tầng | Đường dẫn file (trong `backend/gym-api`) | Thao tác |
|---|---|---|
| Cấu hình | `src/main/resources/application.yml`, `application-dev.yml` | Sửa |
| Web Static Config | `src/main/java/com/gymmanagement/api/admin/member/MemberWebConfig.java` | Sửa |
| Shared Cache | `src/main/java/com/gymmanagement/api/shared/cache/AdminLookupCache.java` | **Tạo mới** |
| DTO (Trainer) | `src/main/java/com/gymmanagement/api/trainer/dto/TrainerOption.java` | **Tạo mới** |
| Repository (Trainer) | `src/main/java/com/gymmanagement/api/trainer/repository/TrainerRepository.java` | Sửa |
| Service (Trainer) | `src/main/java/com/gymmanagement/api/trainer/service/TrainerService.java` | Sửa |
| Security Guard | `src/main/java/com/gymmanagement/api/admin/security/PortalAccountGuard.java` | Sửa |
| Evict Hooks | `AuthService.java`, `ReceptionistService.java`, `MemberService.java` | Sửa nhẹ (gọi evict) |
| Admin Facade & MVC | `GymApiMemberClient.java`, `ScheduleManagementController.java`, `TrainerReviewManagementController.java`, `OperationsManagementController.java` | Sửa |
| DTO (Schedule) | `src/main/java/com/gymmanagement/api/booking/dto/ScheduleBookingRow.java` | **Tạo mới** |
| Repository (Booking) | `src/main/java/com/gymmanagement/api/booking/repository/BookingRepository.java` | Sửa |
| Service (Schedule) | `src/main/java/com/gymmanagement/api/booking/service/ScheduleService.java` | Sửa |
| Entity (Review) | `src/main/java/com/gymmanagement/api/booking/entity/Review.java` | Sửa (thêm Index) |
| Service (Review) | `src/main/java/com/gymmanagement/api/booking/service/TrainerReviewService.java` | Sửa |
| Templates (UI) | `templates/fragments/sidebar.html`, `templates/schedule/index.html`, `templates/reviews/index.html`, `templates/operations/training-history.html` | Sửa nhẹ |
| Kiểm thử | `ScheduleServiceTest.java`, `ScheduleManagementTest.java`, `AdminQueryPerformanceTest.java` | Sửa |

---

## Step 1: Tối ưu Giao thức Mạng Cloud MySQL (Aiven), HikariCP Keepalive, Thymeleaf & Browser Static Cache

- [x] **1.1 Nâng cấp `application.yml` và `application-dev.yml`**
  - Tại `src/main/resources/application.yml`, cập nhật khối `thymeleaf`, `web.resources`, `datasource` (thêm cờ tối ưu MySQL Connector/J + HikariCP):
  ```yaml
    thymeleaf:
      cache: ${THYMELEAF_CACHE:true}

    web:
      resources:
        cache:
          cachecontrol:
            max-age: 7d
            cache-public: true

    servlet:
      multipart:
        max-file-size: 5MB
        max-request-size: 6MB

    datasource:
      url: ${SPRING_DATASOURCE_URL:jdbc:mysql://${MYSQL_HOST:localhost}:${MYSQL_PORT:3306}/${GYM_DB_NAME:gym_db}?sslMode=${MYSQL_SSL_MODE:PREFERRED}&serverTimezone=UTC&characterEncoding=UTF-8&useLocalSessionState=true&useLocalTransactionState=true&elideSetAutoCommits=true&cachePrepStmts=true&prepStmtCacheSize=250&prepStmtCacheSqlLimit=2048&useServerPrepStmts=true&tcpKeepAlive=true}
      username: ${SPRING_DATASOURCE_USERNAME:${MYSQL_USER:gym_user}}
      password: ${SPRING_DATASOURCE_PASSWORD:${MYSQL_PASSWORD:}}
      hikari:
        minimum-idle: 5
        maximum-pool-size: 10
        keepalive-time: 120000
        max-lifetime: 600000
        connection-timeout: 10000
  ```
  - Tại `src/main/resources/application-dev.yml`, đổi `spring.thymeleaf.cache` sang `${THYMELEAF_CACHE:true}` (chỉ giữ `cache: false` trong `application-local.yml`):
  ```yaml
  spring:
    thymeleaf:
      cache: ${THYMELEAF_CACHE:true}
  ```
  - **Guide:**
    - **Bộ 3 cờ giảm RTT quyết định cho Cloud MySQL (`useLocalSessionState=true`, `useLocalTransactionState=true`, `elideSetAutoCommits=true`):** Khi có 3 cờ này, `mysql-connector-j` theo dõi trạng thái `readOnly` và `autocommit` ngay trên RAM của JVM, **không gửi** các lệnh `SET SESSION TRANSACTION READ ONLY` và `SET autocommit=0/1` qua mạng tới Aiven ở đầu/cuối mỗi `@Transactional(readOnly = true)` — cắt giảm ngay 3–4 chuyến RTT (~250ms) cho mỗi giao dịch!
    - **`keepalive-time: 120000` (2 phút) & `max-lifetime: 600000` (10 phút):** Các tường lửa Cloud (như Aiven) thường ngắt ngầm kết nối TCP/SSL rảnh rỗi sau ~5–10 phút. Giữ ấm kết nối định kỳ dưới nền giúp khi người dùng bấm chuyển tab luôn có sẵn kết nối SSL sống 100%, không bao giờ bị khựng 300–500ms để bắt tay lại TLS/SSL.
    - **`spring.web.resources.cache.cachecontrol`:** Khi `ResourceHttpRequestHandler` gắn sẵn header `Cache-Control: public, max-age=604800` cho `/css/app.css`, `/images/pulsefit-logo.png`, `/images/app-icons.svg`, bộ lọc `CacheControlHeadersWriter` của Spring Security 6 sẽ tự động giữ nguyên header này (chỉ áp dụng cho file tĩnh, còn toàn bộ trang HTML `/admin/**` vẫn được bảo vệ bằng `no-store`).

- [x] **1.2 Thêm `CacheControl` cho ảnh đại diện tải lên trong `MemberWebConfig.java`** (`src/main/java/com/gymmanagement/api/admin/member/MemberWebConfig.java`)
  ```java
  package com.gymmanagement.api.admin.member;

  import java.time.Duration;
  import org.springframework.context.annotation.Configuration;
  import org.springframework.http.CacheControl;
  import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
  import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

  @Configuration
  public class MemberWebConfig implements WebMvcConfigurer {
      private final AvatarStorage avatarStorage;

      public MemberWebConfig(AvatarStorage avatarStorage) {
          this.avatarStorage = avatarStorage;
      }

      @Override
      public void addResourceHandlers(ResourceHandlerRegistry registry) {
          String location = avatarStorage.directory().toUri().toString();
          if (!location.endsWith("/")) {
              location += "/";
          }
          registry.addResourceHandler("/uploads/member-avatars/**")
                  .addResourceLocations(location)
                  .setCacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic());
      }
  }
  ```
  - **Guide:** Mỗi ảnh đại diện khi lưu trong `AvatarStorage` đều được đặt tên file mới kèm chuỗi UUID duy nhất, nên việc bật cache trình duyệt 7 ngày là hoàn toàn an toàn (khi đổi avatar sẽ sinh URL mới, không bao giờ dính ảnh cũ).

---

## Step 2: Xây dựng `AdminLookupCache` & Truy vấn Chiếu Nhẹ `TrainerOption` (0 RTT cho Guard & Dropdown PT)

- [x] **2.1 Tạo mới `AdminLookupCache.java`** (`src/main/java/com/gymmanagement/api/shared/cache/AdminLookupCache.java`)
  ```java
  package com.gymmanagement.api.shared.cache;

  import com.gymmanagement.api.auth.entity.AppUser;
  import com.gymmanagement.api.auth.entity.UserRole;
  import com.gymmanagement.api.trainer.dto.TrainerOption;
  import java.time.Duration;
  import java.util.List;
  import java.util.UUID;
  import java.util.concurrent.ConcurrentHashMap;
  import java.util.function.Supplier;
  import org.springframework.stereotype.Component;

  /**
   * Bộ nhớ đệm TTL ngắn trong RAM cho các dữ liệu tra cứu lặp lại trên mỗi lần chuyển trang Admin
   * (trạng thái phiên tài khoản ở PortalAccountGuard và danh sách lựa chọn PT ở ô lọc dropdown).
   * Mọi thao tác cập nhật tài khoản hoặc PT đều gọi evict tức thì để đảm bảo không bao giờ đọc dữ liệu cũ.
   */
  @Component
  public class AdminLookupCache {
      private static final long ACCOUNT_TTL_NANOS = Duration.ofSeconds(30).toNanos();
      private static final long TRAINER_OPTIONS_TTL_NANOS = Duration.ofSeconds(60).toNanos();

      private final ConcurrentHashMap<UUID, CacheEntry<AccountSnapshot>> accountCache = new ConcurrentHashMap<>();
      private volatile CacheEntry<List<TrainerOption>> trainerOptionsEntry;

      public AccountSnapshot getOrLoadAccount(UUID accountId, Supplier<AppUser> loader) {
          long now = System.nanoTime();
          CacheEntry<AccountSnapshot> cached = accountCache.get(accountId);
          if (cached != null && now - cached.createdAtNanos() < ACCOUNT_TTL_NANOS) {
              return cached.value();
          }
          AppUser user = loader.get();
          if (user == null) {
              accountCache.remove(accountId);
              return null;
          }
          AccountSnapshot snapshot = new AccountSnapshot(
                  user.isEnabled(),
                  user.isLocked(),
                  user.getCredentialVersion(),
                  user.getRole(),
                  user.isMustChangePassword());
          accountCache.put(accountId, new CacheEntry<>(snapshot, now));
          return snapshot;
      }

      public void evictAccount(UUID accountId) {
          if (accountId != null) {
              accountCache.remove(accountId);
          }
      }

      public List<TrainerOption> getOrLoadTrainerOptions(Supplier<List<TrainerOption>> loader) {
          long now = System.nanoTime();
          CacheEntry<List<TrainerOption>> current = trainerOptionsEntry;
          if (current != null && now - current.createdAtNanos() < TRAINER_OPTIONS_TTL_NANOS) {
              return current.value();
          }
          List<TrainerOption> loaded = List.copyOf(loader.get());
          trainerOptionsEntry = new CacheEntry<>(loaded, now);
          return loaded;
      }

      public void evictTrainerOptions() {
          trainerOptionsEntry = null;
      }

      public void clearAll() {
          accountCache.clear();
          trainerOptionsEntry = null;
      }

      public record AccountSnapshot(
              boolean enabled,
              boolean locked,
              long credentialVersion,
              UserRole role,
              boolean mustChangePassword) {
      }

      private record CacheEntry<T>(T value, long createdAtNanos) {
      }
  }
  ```
  - **Guide:**
    - Dùng `System.nanoTime()` (monotonic clock) thay vì `System.currentTimeMillis()` giúp tính TTL chính xác tuyệt đối, không bị lệch khi hệ điều hành đồng bộ giờ NTP.
    - Chỉ lưu `AccountSnapshot` bất biến (5 trường boolean/enum/long nhỏ gọn), tuyệt đối **không** lưu JPA Entity `AppUser` vào cache để tránh rò rỉ Hibernate Session!

- [x] **2.2 Tạo record `TrainerOption.java` và bổ sung truy vấn chiếu nhẹ trong `TrainerRepository` & `TrainerService`**
  - Tạo file `src/main/java/com/gymmanagement/api/trainer/dto/TrainerOption.java`:
  ```java
  package com.gymmanagement.api.trainer.dto;

  import java.util.UUID;

  public record TrainerOption(
          UUID id,
          String fullName,
          String employeeCode,
          boolean active) {
  }
  ```
  - Tại `src/main/java/com/gymmanagement/api/trainer/repository/TrainerRepository.java`, thêm câu JPQL chiếu đúng 4 cột mỏng (không chạm vào bảng `reviews`, không kéo cột `TEXT biography`):
  ```java
  import com.gymmanagement.api.trainer.dto.TrainerOption;
  import org.springframework.data.jpa.repository.Query;
  // ...
  @Query("""
          select new com.gymmanagement.api.trainer.dto.TrainerOption(
              t.id, a.displayName, t.employeeCode,
              case when a.enabled = true and a.locked = false then true else false end)
          from Trainer t
          join t.account a
          order by a.displayName asc
          """)
  List<TrainerOption> findAllOptions();
  ```
  - Tại `src/main/java/com/gymmanagement/api/trainer/service/TrainerService.java`:
    1. Inject thêm `AdminLookupCache lookupCache` (có thể dùng `@Autowired` constructor mới và giữ constructor cũ truyền `null` nếu cần tương thích).
    2. Thêm hàm `findAllOptions()` phục vụ riêng cho các ô lọc `<select>` PT:
    ```java
    @Transactional(readOnly = true)
    public List<TrainerOption> findAllOptions() {
        if (lookupCache == null) {
            return trainerRepository.findAllOptions();
        }
        return lookupCache.getOrLoadTrainerOptions(trainerRepository::findAllOptions);
    }
    ```
    3. Gọi `if (lookupCache != null) lookupCache.evictTrainerOptions();` ở cuối 3 hàm thay đổi dữ liệu PT: `create(...)`, `update(...)`, và `updateActiveStatus(...)` (trong `updateActiveStatus`, gọi thêm `lookupCache.evictAccount(trainer.getAccount().getId())`).
  - **Guide:** Tách `TrainerOption` làm top-level record giúp Hibernate 6 biên dịch `select new com.gymmanagement.api.trainer.dto.TrainerOption(...)` mượt mà. Kể từ lần mở tab đầu tiên, mọi lần bấm qua lại giữa **Lịch PT**, **Đánh giá PT**, **Lịch sử buổi PT** sẽ nạp danh sách PT trong **0ms (0 câu SQL)**. Ngay khi Admin thêm/sửa PT ở trang Quản lý PT, cache tự xóa tức thì để dropdown cập nhật ngay PT mới!

- [x] **2.3 Tích hợp `AdminLookupCache` vào `PortalAccountGuard` & gắn `evictAccount` tại các Service xác thực**
  - Cập nhật `src/main/java/com/gymmanagement/api/admin/security/PortalAccountGuard.java`:
  ```java
  package com.gymmanagement.api.admin.security;

  import com.gymmanagement.api.auth.entity.UserRole;
  import com.gymmanagement.api.auth.repository.AppUserRepository;
  import com.gymmanagement.api.shared.cache.AdminLookupCache;
  import com.gymmanagement.api.shared.cache.AdminLookupCache.AccountSnapshot;
  import jakarta.servlet.http.HttpServletRequest;
  import jakarta.servlet.http.HttpServletResponse;
  import java.util.UUID;
  import org.springframework.beans.factory.ObjectProvider;
  import org.springframework.beans.factory.annotation.Autowired;
  import org.springframework.context.annotation.Configuration;
  import org.springframework.security.core.context.SecurityContextHolder;
  import org.springframework.web.servlet.HandlerInterceptor;
  import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
  import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

  @Configuration
  public class PortalAccountGuard implements WebMvcConfigurer {
      private final AppUserRepository accounts;
      private final AdminLookupCache lookupCache;

      public PortalAccountGuard(AppUserRepository accounts) {
          this(accounts, (AdminLookupCache) null);
      }

      @Autowired
      public PortalAccountGuard(AppUserRepository accounts, ObjectProvider<AdminLookupCache> lookupCacheProvider) {
          this(accounts, lookupCacheProvider == null ? null : lookupCacheProvider.getIfAvailable());
      }

      private PortalAccountGuard(AppUserRepository accounts, AdminLookupCache lookupCache) {
          this.accounts = accounts;
          this.lookupCache = lookupCache;
      }

      @Override
      public void addInterceptors(InterceptorRegistry registry) {
          registry.addInterceptor(new HandlerInterceptor() {
              @Override
              public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
                  var authentication = SecurityContextHolder.getContext().getAuthentication();
                  if (authentication == null || !(authentication.getPrincipal() instanceof GymApiPrincipal principal)) return true;
                  UUID accountId = UUID.fromString(principal.id());
                  AccountSnapshot account = loadSnapshot(accountId);
                  if (account == null || !account.enabled() || account.locked()
                          || account.credentialVersion() != principal.credentialVersion()
                          || !account.role().name().equals(principal.role())) {
                      if (lookupCache != null) lookupCache.evictAccount(accountId);
                      SecurityContextHolder.clearContext();
                      var session = request.getSession(false);
                      if (session != null) session.invalidate();
                      response.sendRedirect(request.getContextPath() + "/login?expired");
                      return false;
                  }
                  if (account.role() == UserRole.RECEPTIONIST && account.mustChangePassword()
                          && !"/staff/change-password".equals(request.getRequestURI().substring(request.getContextPath().length()))) {
                      response.sendRedirect(request.getContextPath() + "/staff/change-password");
                      return false;
                  }
                  return true;
              }
          }).addPathPatterns("/admin", "/admin/**", "/staff", "/staff/**");
      }

      private AccountSnapshot loadSnapshot(UUID accountId) {
          if (lookupCache != null) {
              return lookupCache.getOrLoadAccount(accountId, () -> accounts.findById(accountId).orElse(null));
          }
          var acc = accounts.findById(accountId).orElse(null);
          return acc == null ? null : new AccountSnapshot(
                  acc.isEnabled(), acc.isLocked(), acc.getCredentialVersion(), acc.getRole(), acc.isMustChangePassword());
      }
  }
  ```
  - Gắn lệnh xóa cache tài khoản `lookupCache.evictAccount(...)` (qua `ObjectProvider<AdminLookupCache>` để không phá vỡ bất kỳ constructor cũ nào trong unit test):
    - `AuthService.java`: gọi `evictAccount(user.getId())` cuối hàm `changePassword(...)` và `forgotPassword(...)`.
    - `ReceptionistService.java`: gọi `evictAccount(account.getId())` cuối hàm `update(...)`, `updateStatus(...)` và `resetPassword(...)`.
    - `MemberService.java`: gọi `evictAccount(account.getId())` cuối hàm `updateLockedStatus(...)` và `updateActiveStatus(...)`.
  - **Guide:** Nhờ `ObjectProvider<AdminLookupCache>`, tất cả `@WebMvcTest` cũ (như `ReceptionistPortalTest.revokedWebSessionIsRejected`) không import `AdminLookupCache` vẫn chạy thẳng qua `accounts.findById` và xanh 100%, trong khi ứng dụng thật cắt bỏ hoàn toàn 1 chuyến RTT tới Aiven trên mỗi lần bấm chuột!

- [x] **2.4 Đưa `findTrainerOptions` vào `GymApiMemberClient` và 3 Controller có ô lọc PT**
  - Trong `GymApiMemberClient.java`, bổ sung record `TrainerOptionView` và hàm `findTrainerOptions`:
  ```java
  public List<TrainerOptionView> findTrainerOptions(GymApiPrincipal principal) {
      return execute(() -> trainerService.findAllOptions().stream()
              .map(t -> new TrainerOptionView(t.id().toString(), t.fullName(), t.employeeCode(), t.active()))
              .toList());
  }

  public record TrainerOptionView(
          String id,
          String fullName,
          String employeeCode,
          boolean active) {
  }
  ```
  - Đổi `client.findTrainers(principal)` thành `client.findTrainerOptions(principal)` tại 3 nơi:
    1. `ScheduleManagementController.java` (dòng 78)
    2. `TrainerReviewManagementController.java` (dòng 27)
    3. `OperationsManagementController.java` (dòng 102 — hàm `trainingHistory`)
  - **Guide:** Các trường được gọi trên Thymeleaf ở cả 3 trang (`trainer.id()`, `trainer.fullName()`, `trainer.employeeCode()`) trùng khớp 100% với `TrainerOptionView`, nên không phải sửa bất kỳ biểu thức Thymeleaf nào của ô `<select>`.

---

## Step 3: Tối ưu Chuyên biệt `Xem Lịch PT` (`/admin/schedule`) bằng Slim DTO Projection

- [x] **3.1 Tạo mới record chiếu mỏng `ScheduleBookingRow.java`** (`src/main/java/com/gymmanagement/api/booking/dto/ScheduleBookingRow.java`)
  ```java
  package com.gymmanagement.api.booking.dto;

  import com.gymmanagement.api.booking.entity.BookingStatus;
  import java.time.Instant;
  import java.util.UUID;

  /**
   * Bản ghi chiếu mỏng (12 cột scalar) phục vụ riêng cho bảng Lịch PT tuần / ngày / khoảng ngày,
   * loại bỏ việc JOIN thừa 3 bảng (member.account, subscription, availability) và các cột TEXT nặng.
   */
  public record ScheduleBookingRow(
          UUID bookingId,
          Instant scheduledStartAt,
          Instant scheduledEndAt,
          BookingStatus status,
          UUID memberId,
          String memberFullName,
          String memberPhone,
          String memberAvatarUrl,
          UUID trainerId,
          String trainerEmployeeCode,
          String trainerAvatarUrl,
          String trainerDisplayName) {
  }
  ```

- [x] **3.2 Bổ sung 3 câu JPQL Projection gọn nhẹ vào `BookingRepository.java`** (`src/main/java/com/gymmanagement/api/booking/repository/BookingRepository.java`)
  ```java
  import com.gymmanagement.api.booking.dto.ScheduleBookingRow;
  // ...
  @Query("""
          select new com.gymmanagement.api.booking.dto.ScheduleBookingRow(
              b.id, b.scheduledStartAt, b.scheduledEndAt, b.status,
              m.id, m.fullName, m.phone, m.avatarUrl,
              t.id, t.employeeCode, t.avatarUrl, ta.displayName)
          from Booking b
          join b.member m
          join b.trainer t
          join t.account ta
          where b.scheduledStartAt >= :from and b.scheduledStartAt < :to
          order by b.scheduledStartAt asc
          """)
  List<ScheduleBookingRow> findScheduleRowsBetween(@Param("from") Instant from, @Param("to") Instant to);

  @Query("""
          select new com.gymmanagement.api.booking.dto.ScheduleBookingRow(
              b.id, b.scheduledStartAt, b.scheduledEndAt, b.status,
              m.id, m.fullName, m.phone, m.avatarUrl,
              t.id, t.employeeCode, t.avatarUrl, ta.displayName)
          from Booking b
          join b.member m
          join b.trainer t
          join t.account ta
          where b.scheduledStartAt >= :from
          order by b.scheduledStartAt asc
          """)
  List<ScheduleBookingRow> findScheduleRowsFrom(@Param("from") Instant from);

  @Query("""
          select new com.gymmanagement.api.booking.dto.ScheduleBookingRow(
              b.id, b.scheduledStartAt, b.scheduledEndAt, b.status,
              m.id, m.fullName, m.phone, m.avatarUrl,
              t.id, t.employeeCode, t.avatarUrl, ta.displayName)
          from Booking b
          join b.member m
          join b.trainer t
          join t.account ta
          where b.scheduledStartAt < :to
          order by b.scheduledStartAt asc
          """)
  List<ScheduleBookingRow> findScheduleRowsUntil(@Param("to") Instant to);
  ```
  - **Guide:**
    - So sánh trực tiếp câu SQL sinh ra:
      - **Cũ:** `SELECT` hơn **70 cột** (gồm 4 cột `TEXT` lớn) qua **8 bảng vật lý** (`bookings` + `members` + `app_users` + `trainers` + `staff` + `app_users` + `member_subscriptions` + `pt_availabilities`), sau đó Hibernate phải khởi tạo 6 đối tượng Entity được quản lý cho mỗi lịch đặt.
      - **Mới:** `SELECT` đúng **12 cột nhỏ**, chỉ chạm các bảng thực sự hiển thị (`bookings` + `members` + `trainers`/`staff` + `app_users`), bám thẳng vào chỉ mục `idx_bookings_scheduled_start`, truyền qua mạng SSL từ Aiven nhanh nhất có thể!
    - *(Lưu ý: Trang xem chi tiết 1 lịch `/admin/schedule/{bookingId}` vẫn giữ nguyên hàm `findWithDetailsById(bookingId)` nên vẫn hiển thị đầy đủ 13 trường chi tiết không thiếu trường nào).*

- [x] **3.3 Cập nhật `ScheduleService.java` xử lý trực tiếp trên `ScheduleBookingRow`** (`src/main/java/com/gymmanagement/api/booking/service/ScheduleService.java`)
  - Đổi `weeklySchedule`, `dailySchedule`, `rangeSchedule` và các hàm phụ `filterBookings`, `matchesTrainer`, `groupByTrainer`, `buildResponse`, `toSlot` sang dùng `ScheduleBookingRow`:
  ```java
  // Trong weeklySchedule & dailySchedule:
  List<ScheduleBookingRow> bookings = filterBookings(
          bookingRepository.findScheduleRowsBetween(from, to),
          keyword, trainerId, status);

  // Trong rangeSchedule:
  List<ScheduleBookingRow> rawBookings;
  if (fromDate != null && toDate != null) {
      Instant from = fromDate.atStartOfDay(VIETNAM).toInstant();
      Instant to   = toDate.plusDays(1).atStartOfDay(VIETNAM).toInstant();
      rawBookings = bookingRepository.findScheduleRowsBetween(from, to);
  } else if (fromDate != null) {
      Instant from = fromDate.atStartOfDay(VIETNAM).toInstant();
      rawBookings = bookingRepository.findScheduleRowsFrom(from);
  } else {
      Instant to = toDate.plusDays(1).atStartOfDay(VIETNAM).toInstant();
      rawBookings = bookingRepository.findScheduleRowsUntil(to);
  }
  ```
  - Cập nhật các helper `filterBookings`, `matchesTrainer`, `groupByTrainer`, `buildResponse`, `toSlot` đọc trực tiếp từ `b.trainerId()`, `b.trainerDisplayName()`, `b.trainerEmployeeCode()`, `b.trainerAvatarUrl()`, `b.memberId()`, `b.memberFullName()`, `b.memberPhone()`, `b.memberAvatarUrl()`, `b.scheduledStartAt()`, `b.scheduledEndAt()`, `b.status()`.

- [x] **3.4 Cập nhật `ScheduleServiceTest.java` & `ScheduleManagementTest.java` tương thích mới**
  - Tại `src/test/java/com/gymmanagement/api/booking/service/ScheduleServiceTest.java`: đổi 2 dòng stub `findByScheduledStartAtBetweenOrderByScheduledStartAtAsc` sang `findScheduleRowsBetween` trả về `ScheduleBookingRow` tương ứng (giữ nguyên test `mapsAll13BookingDetailFieldsInVietnamTimezone` dùng `Booking`).
  - Tại `src/test/java/com/gymmanagement/api/admin/controller/ScheduleManagementTest.java`: đổi dòng stub `when(client.findTrainers(any()))` sang `when(client.findTrainerOptions(any()))`.

---

## Step 4: Tối ưu Chuyên biệt `Xem Đánh Giá PT` (`/admin/trainer-reviews`) — Thêm Index, Xóa Duplicate JOIN & Slim Projection

- [x] **4.1 Bổ sung `@Index` sắp xếp và lọc sao vào `Review.java`** (`src/main/java/com/gymmanagement/api/booking/entity/Review.java`)
  ```java
  import jakarta.persistence.Index;
  // ...
  @Entity
  @Table(name = "reviews", indexes = {
          @Index(name = "idx_reviews_created_at", columnList = "created_at"),
          @Index(name = "idx_reviews_rating_created", columnList = "rating_stars,created_at")
  })
  ```
  - **Guide:** Màn hình Đánh giá PT luôn sắp xếp `ORDER BY created_at DESC` và thường lọc theo `rating_stars`. Hai chỉ mục này giúp MySQL đọc thẳng theo thứ tự Index mà không tốn bước `Using filesort`.

- [x] **4.2 Nâng cấp `TrainerReviewService.java` dùng `CriteriaBuilder.construct` chiếu mỏng 9 cột** (`src/main/java/com/gymmanagement/api/booking/service/TrainerReviewService.java`)
  ```java
  package com.gymmanagement.api.booking.service;

  import com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewItem;
  import com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewResponse;
  import com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewStats;
  import com.gymmanagement.api.booking.entity.Review;
  import com.gymmanagement.api.booking.repository.ReviewRepository;
  import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
  import jakarta.persistence.EntityManager;
  import jakarta.persistence.criteria.JoinType;
  import jakarta.persistence.criteria.Predicate;
  import java.time.Instant;
  import java.util.ArrayList;
  import java.util.List;
  import java.util.Locale;
  import java.util.UUID;
  import org.springframework.stereotype.Service;
  import org.springframework.transaction.annotation.Transactional;

  @Service
  public class TrainerReviewService {
      private final ReviewRepository reviewRepository;
      private final EntityManager entityManager;

      public TrainerReviewService(ReviewRepository reviewRepository, EntityManager entityManager) {
          this.reviewRepository = reviewRepository;
          this.entityManager = entityManager;
      }

      @Transactional(readOnly = true)
      public TrainerReviewResponse findAll(String query, UUID trainerId, Integer rating) {
          List<ReviewRow> rows = queryReviewRows(query, trainerId, rating);
          double average = rows.isEmpty() ? 0
                  : rows.stream().mapToInt(ReviewRow::ratingStars).average().orElse(0);
          TrainerReviewStats stats = new TrainerReviewStats(
                  rows.size(),
                  Math.round(average * 10.0) / 10.0,
                  rows.stream().filter(r -> r.ratingStars() == 5).count(),
                  rows.stream().filter(r -> r.comment() != null && !r.comment().isBlank()).count());
          List<TrainerReviewItem> items = rows.stream()
                  .map(r -> new TrainerReviewItem(
                          r.id().toString(),
                          r.trainerId().toString(),
                          r.trainerName(),
                          r.trainerAvatarUrl(),
                          r.memberName(),
                          r.memberPhone(),
                          r.ratingStars(),
                          r.comment(),
                          r.createdAt()))
                  .toList();
          return new TrainerReviewResponse(items, stats);
      }

      @Transactional(readOnly = true)
      public TrainerReviewItem findById(UUID reviewId) {
          return toItem(reviewRepository.findDetailById(reviewId)
                  .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đánh giá")));
      }

      private List<ReviewRow> queryReviewRows(String query, UUID trainerId, Integer rating) {
          var cb = entityManager.getCriteriaBuilder();
          var cq = cb.createQuery(ReviewRow.class);
          var root = cq.from(Review.class);
          var booking = root.join("booking", JoinType.INNER);
          var member = booking.join("member", JoinType.INNER);
          var trainer = booking.join("trainer", JoinType.INNER);
          var trainerAccount = trainer.join("account", JoinType.INNER);

          cq.select(cb.construct(
                  ReviewRow.class,
                  root.get("id"),
                  trainer.get("id"),
                  trainerAccount.get("displayName"),
                  trainer.get("avatarUrl"),
                  member.get("fullName"),
                  member.get("phone"),
                  root.get("ratingStars"),
                  root.get("comment"),
                  root.get("createdAt")));

          List<Predicate> predicates = new ArrayList<>();
          if (trainerId != null) {
              predicates.add(cb.equal(trainer.get("id"), trainerId));
          }
          if (rating != null) {
              predicates.add(cb.equal(root.get("ratingStars"), rating));
          }
          if (query != null && !query.isBlank()) {
              String escaped = query.trim().toLowerCase(Locale.ROOT)
                      .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
              String pattern = "%" + escaped + "%";
              predicates.add(cb.or(
                      cb.like(cb.lower(member.get("fullName")), pattern, '\\'),
                      cb.like(cb.lower(member.get("phone")), pattern, '\\'),
                      cb.like(cb.lower(trainerAccount.get("displayName")), pattern, '\\'),
                      cb.like(cb.lower(root.get("comment")), pattern, '\\')));
          }
          if (!predicates.isEmpty()) {
              cq.where(cb.and(predicates.toArray(Predicate[]::new)));
          }
          cq.orderBy(cb.desc(root.get("createdAt")));
          return entityManager.createQuery(cq).getResultList();
      }

      private TrainerReviewItem toItem(Review review) {
          var booking = review.getBooking();
          return new TrainerReviewItem(review.getId().toString(), booking.getTrainer().getId().toString(),
                  booking.getTrainer().getAccount().getDisplayName(), booking.getTrainer().getAvatarUrl(),
                  booking.getMember().getFullName(), booking.getMember().getPhone(), review.getRatingStars(),
                  review.getComment(), review.getCreatedAt());
      }

      public record ReviewRow(
              UUID id,
              UUID trainerId,
              String trainerName,
              String trainerAvatarUrl,
              String memberName,
              String memberPhone,
              int ratingStars,
              String comment,
              Instant createdAt) {
      }
  }
  ```
  - **Guide:**
    - **Tại sao `cb.construct(ReviewRow.class, ...)` qua `CriteriaBuilder` tối ưu vượt trội ở đây?**
      1. Xóa sạch lỗi sinh 2 lần `JOIN bookings` (do trước đó vừa `root.join("booking")` trong `Specification` vừa gắn `@EntityGraph("booking")`).
      2. Chỉ lấy **đúng 9 cột scalar** thay vì nạp hơn 55 cột của 5 Entity (bỏ hẳn `Trainer.biography`, `Member.notes`, `Booking.memberNotes`, `Booking.cancelReason`).
      3. Không giữ bất kỳ Entity nào trong Persistence Context của Hibernate!

---

## Step 5: Tối ưu Trình duyệt — Lazy-load Avatar Ngoài & Phản hồi Chuyển Tab Tức thì trên Sidebar

- [x] **5.1 Thêm `loading="lazy" decoding="async"` cho các thẻ `<img>` avatar**
  - Cập nhật các thẻ `<img ... th:src="...AvatarUrl()...">` tại:
    1. `src/main/resources/templates/schedule/index.html` (4 vị trí thẻ `<img>` của PT và Hội viên ở chế độ Tuần & Ngày/Khoảng ngày).
    2. `src/main/resources/templates/reviews/index.html` (1 vị trí thẻ `<img>` của PT).
    3. `src/main/resources/templates/operations/training-history.html` (các thẻ `<img>` avatar của Hội viên và PT nếu có).
  - Ví dụ:
  ```html
  <img th:if="${trainerRow.trainerAvatarUrl() != null and !trainerRow.trainerAvatarUrl().isBlank()}"
       th:src="${trainerRow.trainerAvatarUrl()}" alt="" loading="lazy" decoding="async">
  ```
  - **Guide:** Trong database hiện tại (ví dụ từ `DemoGymDataSeeder`), avatar của PT dùng link ảnh ngoài `https://images.unsplash.com/...`. Khi không có `loading="lazy" decoding="async"`, mỗi lần mở Lịch PT hoặc Đánh giá PT, trình duyệt giữ trạng thái đang tải trang (spinner xoay trên thanh tab) cho tới khi kết nối sang máy chủ Unsplash tải xong ảnh! Gắn `loading="lazy" decoding="async"` cho phép trình duyệt hoàn tất chuyển trang ngay lập tức và giải mã ảnh bất đồng bộ.

- [x] **5.2 Thêm phản hồi chuyển mục tức thì trên Sidebar (`templates/fragments/sidebar.html`)**
  - Trong thẻ `<script>` sẵn có ở cuối `src/main/resources/templates/fragments/sidebar.html`, bổ sung vài dòng xử lý `pointerdown` trên `.sidebar-nav a` để đổi trạng thái `.is-active` ngay lập tức khi ngón tay vừa chạm chuột (0ms visual feedback):
  ```javascript
  document.querySelectorAll('.sidebar-nav a').forEach(function (link) {
    link.addEventListener('pointerdown', function (e) {
      if (e.button !== 0 || e.ctrlKey || e.metaKey || e.shiftKey) return;
      document.querySelectorAll('.sidebar-nav a.is-active').forEach(function (el) {
        el.classList.remove('is-active');
      });
      link.classList.add('is-active');
    });
  });
  ```
  - **Guide:** Kết hợp phản hồi thị giác `0ms` trên menu + `0ms` CSS/Logo từ Browser Cache + `~70ms` (1 RTT duy nhất) từ Aiven MySQL, cảm giác chuyển tab thực tế của người dùng sẽ liền mạch không còn độ khựng 0.5–1.0s.

---

## Step 6: Kiểm thử Tự động Khóa Trần `1 RTT` (`AdminQueryPerformanceTest`) & Xác minh Thực tế

- [x] **6.1 Mở rộng `AdminQueryPerformanceTest.java`** (`src/test/java/com/gymmanagement/api/admin/AdminQueryPerformanceTest.java`)
  - Inject thêm `AdminLookupCache` và `ScheduleService`, gọi `lookupCache.clearAll()` trong `@BeforeEach`, và bổ sung bài kiểm thử chứng minh **tải trang Lịch PT hoặc Đánh giá PT từ lần chuyển tab thứ 2 chỉ tốn ĐÚNG 1 CÂU SQL DUY NHẤT (`== 1` SQL)** và kiểm chứng cơ chế tự xóa cache (`evict`) khi cập nhật PT:
  ```java
  @Test
  void scheduleAndReviewPagesExecuteSingleSqlQueryWithWarmTrainerDropdownCache() {
      var principal = new GymApiPrincipal(
              adminAccount.getId().toString(), "Admin Perf",
              adminAccount.getPhone(), adminAccount.getEmail(), "ADMIN", "in-process", "in-process");

      // Lần 1: Nạp ấm cache dropdown TrainerOption (1 câu SQL nhẹ)
      var optionsFirst = adminClient.findTrainerOptions(principal);
      assertThat(optionsFirst).hasSize(8);

      // Mô phỏng người dùng bấm chuyển sang tab Xem Lịch PT:
      entityManager.clear();
      stats.clear();
      var optionsOnScheduleTab = adminClient.findTrainerOptions(principal); // 0 SQL (từ RAM Cache)
      var weeklySchedule = adminClient.weeklySchedule(principal, today.minusDays(2).toString(), null, null, null); // 1 SQL
      assertThat(optionsOnScheduleTab).hasSize(8);
      assertThat(weeklySchedule).isNotNull();
      assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

      // Mô phỏng người dùng bấm chuyển tiếp sang tab Xem Đánh Giá PT:
      entityManager.clear();
      stats.clear();
      var optionsOnReviewTab = adminClient.findTrainerOptions(principal); // 0 SQL (từ RAM Cache)
      var reviews = adminClient.getTrainerReviews(principal, null, null, null); // 1 SQL
      assertThat(optionsOnReviewTab).hasSize(8);
      assertThat(reviews.reviews()).hasSize(8);
      assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
  }
  ```

- [x] **6.2 Chạy bộ kiểm thử tự động xác nhận toàn bộ đạt `BUILD SUCCESS`:**
  ```powershell
  .\mvnw.cmd -f backend/gym-api/pom.xml test "-Dtest=AdminQueryPerformanceTest,ReportsManagementControllerTest,ScheduleManagementTest,BookingRulesTest,ScheduleServiceTest,ChatServiceTest,HoldRequestLifecycleTest,RealtimeNotificationTest,WebSocketRealtimeIntegrationTest,RevenueReportServiceTest,ReceptionistAuthenticationTest"
  ```
  - **Kết quả đạt được:** Toàn bộ **41/41 tests** (bao gồm **7/7** bài kiểm thử hiệu năng khóa trần `1 câu SQL / tab` trong `AdminQueryPerformanceTest`) **BUILD SUCCESS (`0 failures, 0 errors`)**.

- [ ] **6.3 Kiểm thử thực tế trên trình duyệt với Aiven Cloud MySQL:**
  1. Khởi động lại ứng dụng: `.\mvnw.cmd -f backend/gym-api/pom.xml spring-boot:run`
  2. Đăng nhập vào cổng Admin (`http://localhost:8081/login`), mở thử `Lịch PT` và `Đánh giá PT`, sau đó bấm chuyển qua lại liên tục giữa:
     - **Lịch PT** (`/admin/schedule`) $\leftrightarrow$ **Đánh giá PT** (`/admin/trainer-reviews`) $\leftrightarrow$ **Lịch sử buổi PT** (`/admin/operations/training-history`)
     - Bấm liên tiếp **Tuần trước / Tuần sau / Xem Ngày / Hôm nay** trên trang Lịch PT.
  3. Quan sát tab **Network** trong Chrome DevTools:
     - `app.css`, `pulsefit-logo.png`, `app-icons.svg` báo `(memory cache)` `0 ms`.
     - Thời gian chờ tài liệu HTML (`Waiting for server response / TTFB`) giảm mạnh về sát độ trễ vật lý của 1 gói tin đơn lẻ tới Aiven (~60–100ms thay vì 500–1000ms).
