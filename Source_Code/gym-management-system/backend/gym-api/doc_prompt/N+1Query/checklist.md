# Checklist & Hướng dẫn thực hiện: Xử lý Triệt để N+1 Query & Tối ưu Kiến trúc Dài hạn (Web Admin & API)

Tài liệu này cung cấp lộ trình thực hiện chi tiết từng bước (**step-by-step**) kèm hướng dẫn kỹ thuật (**Guide**), giải quyết tận gốc tình trạng chậm hệ thống trên Web Quản lý Admin/Staff và các API dùng chung, bám sát chuẩn kiến trúc **Modular Monolith** tại `docs/architecture/system-architecture.md` và `docs/architecture/module-boundaries.md`.

---

## 0. Bối cảnh, Phạm vi thống nhất & Mục tiêu Dài hạn

### Hiện trạng so với Kiến trúc đích sau tối ưu

| Hạng mục | Hiện trạng hệ thống (Nguyên nhân gây chậm) | Hành vi mong muốn (Giải pháp căn cơ, lâu dài) |
|---|---|---|
| **Danh sách PT (`/api/v1/trainers`)** *(ảnh hưởng 4 trang Admin + App)* | Bị **`1 + 2M` queries**: 1 câu lấy `Trainer`, `M` câu lấy `AppUser` (do thiếu `@EntityGraph`), `M` câu kéo toàn bộ `Review` của từng PT lên RAM để tính sao trung bình | Cố định **đúng 2 câu SQL (`O(1)`)**: 1 câu `JOIN FETCH` lấy `Trainer + AppUser`, 1 câu `GROUP BY` tính `AVG` & `COUNT` sao cho toàn bộ PT |
| **Lịch sử tập PT (`/admin/operations/training-history`)** | Kéo **toàn bộ bảng `bookings`** lên RAM rồi lọc bằng `.stream()`, sau đó nổ **`2N` queries** trong vòng lặp (`findByBookingId` + `countBySubscriptionId...`) | Lọc động trực tiếp dưới SQL bằng `Specification` + Index, gom batch `TrainingSession` và số buổi PT đang đặt $\rightarrow$ cố định **3 câu SQL (`O(1)`)** |
| **Đánh giá PT (`/admin/trainer-reviews`)** | Kéo toàn bộ bảng `reviews` lên RAM rồi lọc theo PT, số sao, từ khóa bằng Java Stream | Đẩy toàn bộ điều kiện lọc xuống SQL bằng `Specification` + `@EntityGraph` |
| **Chi tiết Hội viên (`/{portal}/members/{id}`)** | Bắn 5 HTTP tuần tự; bị N+1 ở **cả 3 danh sách con**: Lịch sử Check-in, Chỉ số cơ thể (`2K + 1` queries), và Gói tập cũ | Gọi In-Process trực tiếp; gắn đủ `@EntityGraph` cho cả 3 Repository $\rightarrow$ mỗi danh sách con chỉ tốn **1 câu SQL** |
| **Trang chủ (`/admin`, `/staff`) & Giám sát vận hành** | Trang chủ tải toàn bộ bản ghi Check-in cả ngày lên RAM chỉ để hiện 1 con số tổng; thiếu fetch `performedBy.account`; thiếu `@Transactional(readOnly = true)` | Trang chủ dùng câu lệnh `COUNT(*)` nhẹ dưới SQL; bổ sung `performedBy.account` vào `@EntityGraph`; bật `readOnly = true` tắt dirty-checking |
| **Giao tiếp giữa Web Admin và Backend (`GymApiMemberClient`)** | Dùng `RestClient` tự gọi HTTP vòng lại `localhost:8081` (1–5 vòng tuần tự/trang), lặp lại serialize JSON + query kiểm tra JWT ở mỗi request phụ, nguy cơ nghẽn Tomcat Thread Pool | Chuyển toàn bộ sang **gọi trực tiếp Application `@Service` nội bộ (In-Process)** cho cả dữ liệu lẫn Login/Logout, giữ nguyên chữ ký hàm và ranh giới Module |
| **Cơ chế phòng vệ lâu dài khi mở rộng dự án** | Dễ tái phát N+1 nếu thành viên mới thêm quan hệ `LAZY` mà quên gắn `@EntityGraph`; thiếu Index trên cột thời gian | Bổ sung `@Index` vật lý + bật lưới an toàn `default_batch_fetch_size: 30` + khóa trần số câu SQL bằng **Integration Test (`Hibernate Statistics`)** |

### Các rủi ro kỹ thuật đã được xử lý sẵn trong Checklist

| # | Rủi ro khi cải tổ hiệu năng | Giải pháp tích hợp sẵn trong Checklist |
|---|---|---|
| 1 | Viết câu JPQL tĩnh dạng `(:param IS NULL OR col = :param)` khiến bộ tối ưu hóa của MySQL bỏ qua B-Tree Index và quét toàn bảng | **Step 2.1 & 2.4:** Dùng `JpaSpecificationExecutor` + `@EntityGraph` (giống `MemberRepository`) để chỉ sinh mệnh đề `WHERE` cho những bộ lọc thực sự có giá trị, giúp MySQL tận dụng Index 100% |
| 2 | Truyền danh sách rỗng `List.of()` vào mệnh đề `WHERE id IN :ids` gây lỗi cú pháp SQL hoặc truy vấn thừa | **Step 1.3 & 2.3:** Luôn kiểm tra `if (ids.isEmpty())` trước khi gọi các hàm gom nhóm `IN (...)` |
| 3 | Gọi In-Process bỏ qua tầng `@RestController` làm mất kiểm tra `@Valid` trên DTO (ví dụ form Tạo gói tập không gắn `@Valid` ở MVC Controller) | **Step 5.2:** Inject `jakarta.validation.Validator` vào `GymApiMemberClient` để kiểm tra ràng buộc DTO trước khi gọi `@Service`, ném `MemberClientException` y hệt hành vi REST cũ |
| 4 | Đổi cấu trúc `GymApiMemberClient` làm gãy hàng loạt `@WebMvcTest` đang `@MockitoBean GymApiMemberClient` (`ScheduleManagementTest`, `ReceptionistPortalTest`, `ReportsManagementControllerTest`) | **Step 5.2:** Giữ nguyên class `GymApiMemberClient` và **100% chữ ký public methods + records**, chỉ thay ruột từ `RestClient` sang gọi `@Service` nội bộ |
| 5 | Vi phạm ranh giới kiến trúc Modular Monolith nếu tầng `admin` gọi chọc thẳng xuống `Repository` của module khác | **Step 3.4 & Step 5:** Tầng `admin` chỉ gọi qua các Application `@Service` và `DTO`, tuyệt đối không inject bất kỳ `*Repository` nào của nghiệp vụ |
| 6 | Tắt hoàn toàn cache Thymeleaf ở production làm chậm render HTML, nhưng bật cứng lại gây bất tiện khi sửa giao diện ở máy local | **Step 4.3:** Đặt `spring.thymeleaf.cache: ${THYMELEAF_CACHE:true}` ở `application.yml` và ghi đè `cache: false` riêng trong `application-local.yml` / `application-dev.yml` |
| 7 | Tái phát lỗi N+1 sau vài tháng khi có người sửa Entity/DTO mà không bật log SQL kiểm tra | **Step 6.1:** Tạo `AdminQueryPerformanceTest` dùng `Hibernate Statistics` tự động đếm và khóa cứng trần số câu SQL (`<= 3`), báo đỏ ngay khi chạy `mvnw test` |

### Luồng hoạt động tổng quát sau tối ưu

```mermaid
sequenceDiagram
    participant Browser as Admin / Lễ tân (Browser)
    participant Guard as PortalAccountGuard
    participant Web as Admin MVC Controller
    participant Facade as GymApiMemberClient (In-Process Facade)
    participant Svc as Domain Application Service
    participant DB as MySQL (EntityGraph + Batch + Index)

    Browser->>Guard: 1. GET /admin/... (Session Cookie)
    Guard->>DB: Kiểm tra trạng thái tài khoản 1 lần duy nhất (SELECT app_users)
    Guard->>Web: Cho phép vào Controller
    Web->>Facade: 2. Gọi hàm nghiệp vụ (không tốn HTTP / JSON / JwtFilter lặp lại)
    Facade->>Svc: Validate DTO + Gọi trực tiếp @Service trong cùng JVM
    Svc->>DB: 3. Truy vấn tối ưu O(1) (JOIN FETCH / GROUP BY / Specification + Index)
    DB-->>Svc: Trả kết quả trọn gói trong 1 - 3 câu SQL
    Svc-->>Facade: Domain Response DTO
    Facade-->>Web: View Record cho Thymeleaf
    Web-->>Browser: 4. Render HTML tức thì (có Thymeleaf Cache khi chạy thật)
```

### Danh sách các file sẽ tác động

| Tầng | Đường dẫn file (trong `backend/gym-api`) | Thao tác |
|---|---|---|
| Repository (Trainer) | `src/main/java/com/gymmanagement/api/trainer/repository/TrainerRepository.java` | Sửa |
| Repository (Review) | `src/main/java/com/gymmanagement/api/booking/repository/ReviewRepository.java` | Sửa |
| Service (Trainer) | `src/main/java/com/gymmanagement/api/trainer/service/TrainerService.java` | Sửa |
| Entity (Booking) | `src/main/java/com/gymmanagement/api/booking/entity/Booking.java` | Sửa (thêm Index) |
| Repository (Booking) | `src/main/java/com/gymmanagement/api/booking/repository/BookingRepository.java` | Sửa |
| Repository (Session) | `src/main/java/com/gymmanagement/api/booking/repository/TrainingSessionRepository.java` | Sửa |
| Service (History) | `src/main/java/com/gymmanagement/api/booking/service/TrainingHistoryService.java` | Sửa |
| Service (Review) | `src/main/java/com/gymmanagement/api/booking/service/TrainerReviewService.java` | Sửa |
| Repository (CheckIn) | `src/main/java/com/gymmanagement/api/attendance/repository/CheckInRecordRepository.java` | Sửa |
| Repository (PT CheckIn) | `src/main/java/com/gymmanagement/api/attendance/repository/TrainerCheckInRecordRepository.java` | Sửa |
| Repository (Measurement)| `src/main/java/com/gymmanagement/api/measurement/repository/BodyMeasurementRepository.java` | Sửa |
| Repository (Subscription)| `src/main/java/com/gymmanagement/api/membership/repository/MemberSubscriptionRepository.java` | Sửa |
| Repository (Staff) | `src/main/java/com/gymmanagement/api/staff/repository/ReceptionistRepository.java` | Sửa |
| Service (Member) | `src/main/java/com/gymmanagement/api/member/service/MemberService.java` | Sửa |
| Service (Subscription) | `src/main/java/com/gymmanagement/api/membership/service/MemberSubscriptionService.java` | Sửa |
| Service (CheckIn) | `src/main/java/com/gymmanagement/api/attendance/service/CheckInService.java` | Sửa |
| Entity (CheckIn) | `src/main/java/com/gymmanagement/api/attendance/entity/CheckInRecord.java` | Sửa (thêm Index) |
| Entity (Measurement) | `src/main/java/com/gymmanagement/api/measurement/entity/BodyMeasurement.java` | Sửa (thêm Index) |
| Config | `src/main/resources/application.yml`, `application-dev.yml`, `application-local.yml` | Sửa |
| Admin Security | `src/main/java/com/gymmanagement/api/admin/security/GymApiAuthenticationProvider.java` | Sửa |
| Admin Security | `src/main/java/com/gymmanagement/api/admin/security/AdminTokenRevocationHandler.java` | Sửa |
| Admin Config | `src/main/java/com/gymmanagement/api/admin/security/GymApiClientConfig.java` | Sửa / Giữ gọn |
| Admin Facade | `src/main/java/com/gymmanagement/api/admin/member/GymApiMemberClient.java` | Sửa |
| Admin MVC | `src/main/java/com/gymmanagement/api/admin/controller/HomeController.java` | Sửa |
| Kiểm thử hiệu năng | `src/test/java/com/gymmanagement/api/admin/AdminQueryPerformanceTest.java` | **Tạo mới** |

---

## Step 1: Triệt tiêu lỗi `2M + 1` Queries ở Module Huấn luyện viên (`Trainer`)

*(Bước này giúp tăng tốc đồng thời **4 màn hình Admin**: Quản lý PT, Lịch PT, Lịch sử tập PT, Đánh giá PT và API danh sách PT trên Mobile App).*

- [x] **1.1 Bổ sung `@EntityGraph` vào `TrainerRepository.java`** (`src/main/java/com/gymmanagement/api/trainer/repository/TrainerRepository.java`)
  - Cập nhật interface để luôn nạp sẵn `account` (`AppUser`) cùng lúc với `Trainer` và `Staff`:
  ```java
  package com.gymmanagement.api.trainer.repository;

  import com.gymmanagement.api.trainer.entity.Trainer;
  import java.util.List;
  import java.util.Optional;
  import java.util.UUID;
  import org.springframework.data.jpa.repository.EntityGraph;
  import org.springframework.data.jpa.repository.JpaRepository;

  public interface TrainerRepository extends JpaRepository<Trainer, UUID> {
      @Override
      @EntityGraph(attributePaths = "account")
      List<Trainer> findAll();

      @Override
      @EntityGraph(attributePaths = "account")
      Optional<Trainer> findById(UUID id);

      @EntityGraph(attributePaths = "account")
      Optional<Trainer> findByAccountId(UUID accountId);

      @EntityGraph(attributePaths = "account")
      List<Trainer> findBySpecializationContainingIgnoreCase(String specialization);

      boolean existsByEmployeeCode(String employeeCode);
      boolean existsByEmployeeCodeAndIdNot(String employeeCode, UUID id);
  }
  ```
  - **Guide:**
    - `Trainer` kế thừa `Staff` (`InheritanceType.JOINED`), trong đó `Staff.account` được cấu hình `@OneToOne(fetch = FetchType.LAZY)`. Khi chưa có `@EntityGraph`, lệnh `trainerRepository.findAll()` chỉ `JOIN` bảng `trainers` và `staff`, khiến mỗi lần gọi `trainer.getAccount().getDisplayName()` ở `TrainerResponse.of(...)` bị bắn thêm 1 câu `SELECT` riêng vào `app_users`.
    - Gắn `@EntityGraph(attributePaths = "account")` buộc Hibernate sinh 1 câu `LEFT JOIN app_users` duy nhất cho mọi truy vấn lấy thông tin PT.

- [x] **1.2 Thêm câu truy vấn tổng hợp điểm đánh giá (`GROUP BY`) vào `ReviewRepository.java`** (`src/main/java/com/gymmanagement/api/booking/repository/ReviewRepository.java`)
  - Bổ sung hàm `summarizeByTrainerIds` (và kế thừa thêm `JpaSpecificationExecutor<Review>` để dùng tiếp ở Step 2.4):
  ```java
  package com.gymmanagement.api.booking.repository;

  import com.gymmanagement.api.booking.entity.Review;
  import java.util.Collection;
  import java.util.List;
  import java.util.Optional;
  import java.util.UUID;
  import org.springframework.data.domain.Sort;
  import org.springframework.data.jpa.domain.Specification;
  import org.springframework.data.jpa.repository.EntityGraph;
  import org.springframework.data.jpa.repository.JpaRepository;
  import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
  import org.springframework.data.jpa.repository.Query;
  import org.springframework.data.repository.query.Param;

  public interface ReviewRepository extends JpaRepository<Review, UUID>, JpaSpecificationExecutor<Review> {
      Optional<Review> findByBookingId(UUID bookingId);
      List<Review> findByBookingIdIn(Collection<UUID> bookingIds);
      List<Review> findByBookingTrainerIdOrderByCreatedAtDesc(UUID trainerId);

      @Override
      @EntityGraph(attributePaths = {"booking", "booking.member", "booking.trainer", "booking.trainer.account"})
      List<Review> findAll(Specification<Review> spec, Sort sort);

      @EntityGraph(attributePaths = {"booking", "booking.member", "booking.trainer", "booking.trainer.account"})
      List<Review> findAllByOrderByCreatedAtDesc();

      @EntityGraph(attributePaths = {"booking", "booking.member", "booking.trainer", "booking.trainer.account"})
      Optional<Review> findDetailById(UUID id);

      @Query("""
              select r.booking.trainer.id, avg(r.ratingStars), count(r)
              from Review r
              where r.booking.trainer.id in :trainerIds
              group by r.booking.trainer.id
              """)
      List<Object[]> summarizeByTrainerIds(@Param("trainerIds") Collection<UUID> trainerIds);
  }
  ```
  - **Guide:**
    - Trước đây để hiển thị cột `averageRating` và `reviewCount` cho danh sách 20 PT, code phải kéo toàn bộ các dòng `Review` của từng PT lên RAM qua 20 câu SQL riêng lẻ.
    - Với `summarizeByTrainerIds`, MySQL tự tính `AVG` và `COUNT` trên tập `trainerIds` rồi chỉ trả về đúng các con số đã rút gọn trong **1 câu SQL duy nhất**.

- [x] **1.3 Cập nhật `TrainerService.java` sử dụng truy vấn gom nhóm** (`src/main/java/com/gymmanagement/api/trainer/service/TrainerService.java`)
  - Sửa hàm `findAll()` và `toResponse(Trainer)`:
  ```java
  // Thêm import java.util.HashMap; java.util.Map; ở đầu file nếu chưa có

  @Transactional(readOnly = true)
  public List<TrainerResponse> findAll() {
      List<Trainer> trainers = trainerRepository.findAll();
      if (trainers.isEmpty()) {
          return List.of();
      }
      List<UUID> trainerIds = trainers.stream().map(Trainer::getId).toList();
      Map<UUID, ReviewSummary> summaries = loadReviewSummaries(trainerIds);
      return trainers.stream()
              .map(trainer -> {
                  ReviewSummary summary = summaries.getOrDefault(trainer.getId(), ReviewSummary.EMPTY);
                  return TrainerResponse.of(trainer, summary.averageRating(), summary.reviewCount());
              })
              .toList();
  }

  private TrainerResponse toResponse(Trainer trainer) {
      if (trainer.getId() == null) {
          return TrainerResponse.of(trainer, 0, 0);
      }
      ReviewSummary summary = loadReviewSummaries(List.of(trainer.getId()))
              .getOrDefault(trainer.getId(), ReviewSummary.EMPTY);
      return TrainerResponse.of(trainer, summary.averageRating(), summary.reviewCount());
  }

  private Map<UUID, ReviewSummary> loadReviewSummaries(List<UUID> trainerIds) {
      if (trainerIds.isEmpty()) {
          return Map.of();
      }
      Map<UUID, ReviewSummary> result = new HashMap<>();
      for (Object[] row : reviewRepository.summarizeByTrainerIds(trainerIds)) {
          UUID trainerId = (UUID) row[0];
          double avg = row[1] instanceof Number n ? n.doubleValue() : 0.0;
          long count = row[2] instanceof Number n ? n.longValue() : 0L;
          result.put(trainerId, new ReviewSummary(avg, count));
      }
      return result;
  }

  private record ReviewSummary(double averageRating, long reviewCount) {
      static final ReviewSummary EMPTY = new ReviewSummary(0.0, 0L);
  }
  ```
  - **Guide:**
    - Ép kiểu qua `Number` (`row[1] instanceof Number n ? n.doubleValue() : 0.0`) đảm bảo an toàn tuyệt đối trên cả MySQL lẫn H2 (khi chạy test) bất kể driver trả về `Double` hay `BigDecimal`.
    - Kiểm tra `if (trainers.isEmpty())` chặn hoàn toàn nguy cơ sinh câu SQL lỗi `WHERE trainer_id IN ()` khi hệ thống mới khởi tạo chưa có PT nào.
    - Dùng lại `loadReviewSummaries(List.of(trainer.getId()))` ngay trong `toResponse(Trainer)` giúp cả trang Chi tiết PT (`findById`) và Hồ sơ cá nhân PT (`findMine`) cũng không còn kéo thừa toàn bộ danh sách comment đánh giá lên RAM.

---

## Step 2: Xử lý lỗi `2N + 1` Queries & Full-Table Scan ở Lịch sử tập PT & Đánh giá PT

- [x] **2.1 Thêm Index `scheduled_start_at` vào `Booking.java` và nâng cấp `BookingRepository.java`**
  - Tại `src/main/java/com/gymmanagement/api/booking/entity/Booking.java`, bổ sung chỉ mục đơn trên cột `scheduled_start_at` vào `@Table`:
  ```java
  @Entity
  @Table(name = "bookings", indexes = {
          @Index(name = "idx_bookings_scheduled_start", columnList = "scheduled_start_at"),
          @Index(name = "idx_bookings_member_start", columnList = "member_id,scheduled_start_at"),
          @Index(name = "idx_bookings_trainer_start", columnList = "trainer_id,scheduled_start_at"),
          @Index(name = "idx_bookings_subscription_status", columnList = "subscription_id,status")
  })
  ```
  - Tại `src/main/java/com/gymmanagement/api/booking/repository/BookingRepository.java`, cho kế thừa thêm `JpaSpecificationExecutor<Booking>` và khai báo `findAll(Specification<Booking>, Sort)` có gắn `@EntityGraph`:
  ```java
  import org.springframework.data.domain.Sort;
  import org.springframework.data.jpa.domain.Specification;
  import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

  public interface BookingRepository extends JpaRepository<Booking, UUID>, JpaSpecificationExecutor<Booking> {
      @Override
      @EntityGraph(attributePaths = {"member", "trainer", "trainer.account",
              "subscription", "subscription.membershipPackage"})
      List<Booking> findAll(Specification<Booking> specification, Sort sort);

      // ... giữ nguyên toàn bộ các hàm hiện có bên dưới
  ```
  - **Guide:**
    - **Vì sao cần thêm `idx_bookings_scheduled_start`?** Hai index cũ `(member_id, scheduled_start_at)` và `(trainer_id, scheduled_start_at)` đều đặt khóa ngoại ở đầu (leftmost prefix). Khi Admin xem Lịch PT tuần hoặc Lịch sử tập PT toàn phòng mà không chọn riêng 1 PT cụ thể, MySQL không thể dùng 2 index cũ mà phải quét toàn bảng. Thêm `idx_bookings_scheduled_start` giúp mọi truy vấn theo khoảng ngày đều chạy **Index Range Scan** cực nhanh.
    - **Vì sao dùng `Specification` thay vì viết JPQL `(:trainerId IS NULL OR ...)`?** Khi viết điều kiện `OR` với tham số null trong 1 câu SQL cố định, bộ lập kế hoạch của MySQL thường từ bỏ Index. Dùng `Specification` giúp Hibernate chỉ nối đúng các điều kiện mà người dùng thực sự chọn trên bộ lọc!

- [x] **2.2 Bổ sung hàm nạp theo lô vào `TrainingSessionRepository.java`** (`src/main/java/com/gymmanagement/api/booking/repository/TrainingSessionRepository.java`)
  ```java
  package com.gymmanagement.api.booking.repository;

  import com.gymmanagement.api.booking.entity.TrainingSession;
  import java.util.Collection;
  import java.util.List;
  import java.util.Optional;
  import java.util.UUID;
  import org.springframework.data.jpa.repository.JpaRepository;

  public interface TrainingSessionRepository extends JpaRepository<TrainingSession, UUID> {
      Optional<TrainingSession> findByBookingId(UUID bookingId);
      List<TrainingSession> findByBookingIdIn(Collection<UUID> bookingIds);
      List<TrainingSession> findByBookingMemberIdOrderByBookingScheduledStartAtDesc(UUID memberId);
      List<TrainingSession> findByBookingTrainerIdOrderByBookingScheduledStartAtDesc(UUID trainerId);
  }
  ```
  - **Guide:** `TrainingSession` có cột `booking_id` được đánh `unique = true` (tự động có sẵn Unique Index trên MySQL), nên câu truy vấn `WHERE booking_id IN (...)` sẽ lấy toàn bộ ghi chú buổi tập (`note`) chỉ trong 1 lượt đọc Index.

- [x] **2.3 Viết lại `TrainingHistoryService.java` triệt tiêu hoàn toàn `2N + 1` queries** (`src/main/java/com/gymmanagement/api/booking/service/TrainingHistoryService.java`)
  ```java
  package com.gymmanagement.api.booking.service;

  import com.gymmanagement.api.booking.dto.TrainingHistoryDtos.TrainingHistoryResponse;
  import com.gymmanagement.api.booking.dto.TrainingHistoryDtos.TrainingHistoryStats;
  import com.gymmanagement.api.booking.dto.TrainingHistoryDtos.TrainingSessionHistoryItem;
  import com.gymmanagement.api.booking.entity.Booking;
  import com.gymmanagement.api.booking.entity.BookingStatus;
  import com.gymmanagement.api.booking.entity.TrainingSession;
  import com.gymmanagement.api.booking.repository.BookingRepository;
  import com.gymmanagement.api.booking.repository.TrainingSessionRepository;
  import jakarta.persistence.criteria.JoinType;
  import jakarta.persistence.criteria.Predicate;
  import java.time.Instant;
  import java.util.ArrayList;
  import java.util.HashMap;
  import java.util.List;
  import java.util.Locale;
  import java.util.Map;
  import java.util.Set;
  import java.util.UUID;
  import java.util.function.Function;
  import java.util.stream.Collectors;
  import org.springframework.data.domain.Sort;
  import org.springframework.data.jpa.domain.Specification;
  import org.springframework.stereotype.Service;
  import org.springframework.transaction.annotation.Transactional;

  @Service
  public class TrainingHistoryService {
      private static final List<BookingStatus> ACTIVE_BOOKINGS = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);
      private final BookingRepository bookingRepository;
      private final TrainingSessionRepository trainingSessionRepository;

      public TrainingHistoryService(
              BookingRepository bookingRepository,
              TrainingSessionRepository trainingSessionRepository) {
          this.bookingRepository = bookingRepository;
          this.trainingSessionRepository = trainingSessionRepository;
      }

      @Transactional(readOnly = true)
      public TrainingHistoryResponse findAll(
              String query, UUID trainerId, BookingStatus status, Instant from, Instant to) {
          List<Booking> bookings = bookingRepository.findAll(
                  buildSpecification(query, trainerId, status, from, to),
                  Sort.by(Sort.Direction.DESC, "scheduledStartAt"));

          TrainingHistoryStats stats = new TrainingHistoryStats(
                  bookings.size(),
                  bookings.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED).count(),
                  bookings.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).count(),
                  bookings.stream().filter(b -> isCancelledOrRejected(b.getStatus())).count());

          if (bookings.isEmpty()) {
              return new TrainingHistoryResponse(List.of(), stats);
          }

          List<UUID> bookingIds = bookings.stream().map(Booking::getId).toList();
          Map<UUID, TrainingSession> sessionsByBookingId = trainingSessionRepository
                  .findByBookingIdIn(bookingIds)
                  .stream()
                  .collect(Collectors.toMap(
                          s -> s.getBooking().getId(),
                          Function.identity(),
                          (existing, replacement) -> existing));

          Set<UUID> subscriptionIds = bookings.stream()
                  .map(b -> b.getSubscription().getId())
                  .collect(Collectors.toSet());
          Map<UUID, Long> activeCountsBySubscriptionId = new HashMap<>();
          for (Object[] row : bookingRepository.countBySubscriptionIdsAndStatuses(subscriptionIds, ACTIVE_BOOKINGS)) {
              UUID subId = (UUID) row[0];
              long count = row[1] instanceof Number n ? n.longValue() : 0L;
              activeCountsBySubscriptionId.put(subId, count);
          }

          List<TrainingSessionHistoryItem> items = bookings.stream()
                  .map(booking -> toItem(
                          booking,
                          sessionsByBookingId.get(booking.getId()),
                          activeCountsBySubscriptionId.getOrDefault(booking.getSubscription().getId(), 0L)))
                  .toList();

          return new TrainingHistoryResponse(items, stats);
      }

      private Specification<Booking> buildSpecification(
              String query, UUID trainerId, BookingStatus status, Instant from, Instant to) {
          return (root, cq, cb) -> {
              List<Predicate> predicates = new ArrayList<>();
              if (trainerId != null) {
                  predicates.add(cb.equal(root.get("trainer").get("id"), trainerId));
              }
              if (status != null) {
                  predicates.add(cb.equal(root.get("status"), status));
              }
              if (from != null) {
                  predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledStartAt"), from));
              }
              if (to != null) {
                  predicates.add(cb.lessThan(root.get("scheduledStartAt"), to));
              }
              if (query != null && !query.isBlank()) {
                  String escaped = query.trim().toLowerCase(Locale.ROOT)
                          .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                  String pattern = "%" + escaped + "%";
                  var member = root.join("member", JoinType.LEFT);
                  var trainerAccount = root.join("trainer", JoinType.LEFT).join("account", JoinType.LEFT);
                  predicates.add(cb.or(
                          cb.like(cb.lower(member.get("fullName")), pattern, '\\'),
                          cb.like(cb.lower(member.get("phone")), pattern, '\\'),
                          cb.like(cb.lower(trainerAccount.get("displayName")), pattern, '\\')));
              }
              return cb.and(predicates.toArray(Predicate[]::new));
          };
      }

      private TrainingSessionHistoryItem toItem(
              Booking booking, TrainingSession session, long activeBookingCount) {
          var member = booking.getMember();
          var trainer = booking.getTrainer();
          var subscription = booking.getSubscription();
          int effectiveRemaining = Math.max(0,
                  subscription.getRemainingPtSessions() - Math.toIntExact(activeBookingCount));
          return new TrainingSessionHistoryItem(
                  booking.getId().toString(), booking.getScheduledStartAt(), booking.getScheduledEndAt(),
                  member.getId().toString(), member.getFullName(), member.getPhone(), member.getAvatarUrl(),
                  trainer.getId().toString(), trainer.getAccount().getDisplayName(), trainer.getAvatarUrl(),
                  subscription.getMembershipPackage().getName(), effectiveRemaining,
                  booking.getStatus().name(), statusLabel(booking.getStatus()), statusCss(booking.getStatus()),
                  booking.getConfirmedAt(), booking.getCompletedAt(), session == null ? null : session.getNote());
      }

      // ... giữ nguyên isCancelledOrRejected(...), statusLabel(...), statusCss(...) hiện có
  }
  ```
  - **Guide:**
    - Chú ý `s.getBooking().getId()` trong `Collectors.toMap(...)`: Hibernate cho phép đọc khóa chính `.getId()` trực tiếp trên proxy `LAZY` của `s.getBooking()` (vì giá trị `booking_id` đã nằm ngay trên dòng dữ liệu của bảng `training_sessions`), nên **tuyệt đối không phát sinh thêm câu SELECT nào**!
    - Toàn bộ màn hình Lịch sử tập PT giảm từ `1 + 2N` câu SQL (VD: 100 dòng = 201 câu SQL) xuống **đúng 3 câu SQL cố định** (1 câu lấy `Booking` đã lọc, 1 câu lấy `TrainingSession`, 1 câu đếm nhóm `Subscription`).

- [x] **2.4 Đẩy bộ lọc xuống SQL cho `TrainerReviewService.java`** (`src/main/java/com/gymmanagement/api/booking/service/TrainerReviewService.java`)
  - Thay thế việc gọi `findAllByOrderByCreatedAtDesc()` rồi `.stream().filter(...)` bằng `Specification` chạy trực tiếp dưới DB:
  ```java
  // Thêm import jakarta.persistence.criteria.JoinType; jakarta.persistence.criteria.Predicate;
  // java.util.ArrayList; org.springframework.data.domain.Sort; org.springframework.data.jpa.domain.Specification;

  @Transactional(readOnly = true)
  public TrainerReviewResponse findAll(String query, UUID trainerId, Integer rating) {
      List<Review> reviews = reviewRepository.findAll(
              buildSpecification(query, trainerId, rating),
              Sort.by(Sort.Direction.DESC, "createdAt"));
      double average = reviews.isEmpty() ? 0
              : reviews.stream().mapToInt(Review::getRatingStars).average().orElse(0);
      TrainerReviewStats stats = new TrainerReviewStats(
              reviews.size(),
              Math.round(average * 10.0) / 10.0,
              reviews.stream().filter(review -> review.getRatingStars() == 5).count(),
              reviews.stream().filter(review -> review.getComment() != null && !review.getComment().isBlank()).count());
      return new TrainerReviewResponse(reviews.stream().map(this::toItem).toList(), stats);
  }

  private Specification<Review> buildSpecification(String query, UUID trainerId, Integer rating) {
      return (root, cq, cb) -> {
          List<Predicate> predicates = new ArrayList<>();
          var booking = root.join("booking", JoinType.INNER);
          if (trainerId != null) {
              predicates.add(cb.equal(booking.get("trainer").get("id"), trainerId));
          }
          if (rating != null) {
              predicates.add(cb.equal(root.get("ratingStars"), rating));
          }
          if (query != null && !query.isBlank()) {
              String escaped = query.trim().toLowerCase(Locale.ROOT)
                      .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
              String pattern = "%" + escaped + "%";
              var member = booking.join("member", JoinType.LEFT);
              var trainerAccount = booking.join("trainer", JoinType.LEFT).join("account", JoinType.LEFT);
              predicates.add(cb.or(
                      cb.like(cb.lower(member.get("fullName")), pattern, '\\'),
                      cb.like(cb.lower(member.get("phone")), pattern, '\\'),
                      cb.like(cb.lower(trainerAccount.get("displayName")), pattern, '\\'),
                      cb.like(cb.lower(root.get("comment")), pattern, '\\')));
          }
          return cb.and(predicates.toArray(Predicate[]::new));
      };
  }
  ```
  - **Guide:** Khi dữ liệu tích lũy hàng nghìn lượt đánh giá sau nhiều năm, khi Admin chọn lọc theo 1 PT hoặc mức đánh giá 1–2 sao cần kiểm tra, MySQL chỉ truyền đúng các bản ghi thỏa điều kiện về ứng dụng thay vì đọc cả bảng `reviews`.

- [x] **2.5 Kiểm tra biên dịch giữa chừng:**
  ```powershell
  .\mvnw.cmd -f backend/gym-api/pom.xml -q compile
  ```

---

## Step 3: Xóa N+1 ở Chi tiết Hội viên, Check-in, Chỉ số cơ thể & Lễ tân

- [x] **3.1 Bổ sung `@EntityGraph` còn thiếu trong `CheckInRecordRepository.java`** (`src/main/java/com/gymmanagement/api/attendance/repository/CheckInRecordRepository.java`)
  ```java
  public interface CheckInRecordRepository extends JpaRepository<CheckInRecord, UUID> {
      @EntityGraph(attributePaths = {"subscription", "subscription.membershipPackage"})
      List<CheckInRecord> findByMemberIdOrderByCheckInTimeDesc(UUID memberId);

      @EntityGraph(attributePaths = {"member", "subscription", "subscription.membershipPackage",
              "performedBy", "performedBy.account"})
      List<CheckInRecord> findByCheckInTimeBetweenOrderByCheckInTimeDesc(Instant from, Instant to);

      @EntityGraph(attributePaths = {"member", "subscription", "subscription.membershipPackage",
              "performedBy", "performedBy.account"})
      List<CheckInRecord> findTop50ByOrderByCheckInTimeDesc();

      @EntityGraph(attributePaths = {"member", "subscription", "subscription.membershipPackage",
              "performedBy", "performedBy.account"})
      List<CheckInRecord> findByCheckOutTimeIsNullOrderByCheckInTimeDesc();

      // ... giữ nguyên các hàm còn lại
  ```
  - **Guide:**
    - `findByMemberIdOrderByCheckInTimeDesc` được gọi ở cả trang Chi tiết Hội viên trên Web Admin lẫn mục Lịch sử Check-in trên Mobile App, nơi `CheckInRecordResponse.from(...)` đọc `record.getSubscription().getMembershipPackage().getName()`. Gắn `@EntityGraph` cắt bỏ hoàn toàn việc lazy-load gói tập.
    - Thêm `"performedBy.account"` (Hibernate tự sinh `LEFT OUTER JOIN` vì `performedBy` là nullable) giúp các lượt check-in bằng QR (`performedBy == null`) không bị rớt dòng nào, còn các lượt check-in thủ công tại quầy lấy được ngay tên lễ tân mà không tốn thêm query vào `app_users`.

- [x] **3.2 Bổ sung `@EntityGraph` cho `BodyMeasurementRepository.java`** (`src/main/java/com/gymmanagement/api/measurement/repository/BodyMeasurementRepository.java`)
  ```java
  import org.springframework.data.jpa.repository.EntityGraph;

  public interface BodyMeasurementRepository extends JpaRepository<BodyMeasurement, UUID> {
      @EntityGraph(attributePaths = {"enteredBy", "enteredBy.account"})
      List<BodyMeasurement> findByMemberIdOrderByMeasuredAtDesc(UUID memberId);

      @EntityGraph(attributePaths = {"enteredBy", "enteredBy.account"})
      Optional<BodyMeasurement> findFirstByMemberIdOrderByMeasuredAtDesc(UUID memberId);

      List<BodyMeasurement> findByEnteredByIdOrderByMeasuredAtDesc(UUID trainerId);
      List<BodyMeasurement> findByTrainingSessionIdOrderByMeasuredAtAsc(UUID trainingSessionId);
  }
  ```
  - **Guide:** Vì `enteredBy` là nullable (khi hội viên tự nhập chỉ số thì `enteredBy == null`), `@EntityGraph` luôn sinh `LEFT JOIN` nên an toàn cho cả hai trường hợp (tự nhập và PT nhập), triệt tiêu lỗi `2K + 1` queries khi mở trang Chi tiết Hội viên.

- [x] **3.3 Bổ sung `@EntityGraph` cho `MemberSubscriptionRepository.java` & `ReceptionistRepository.java`**
  - Tại `src/main/java/com/gymmanagement/api/membership/repository/MemberSubscriptionRepository.java` (dòng 18):
  ```java
  @EntityGraph(attributePaths = "membershipPackage")
  List<MemberSubscription> findByMemberIdOrderByStartDateDesc(UUID memberId);
  ```
  - Tại `src/main/java/com/gymmanagement/api/staff/repository/ReceptionistRepository.java`:
  ```java
  @Override
  @EntityGraph(attributePaths = "account")
  Optional<Receptionist> findById(UUID id);

  @EntityGraph(attributePaths = "account")
  Optional<Receptionist> findByAccountId(UUID accountId);
  ```
  - **Guide:** Vá nốt nhánh fallback khi xem hội viên đã hết hạn gói tập và trang xem chi tiết lễ tân (`/admin/receptionists/{id}`).

- [x] **3.4 Sửa lỗi nhân đôi `JOIN` trong `MemberService.java` & thêm helper tạo gói tập theo `UUID` trong `MemberSubscriptionService.java`**
  - Tại `src/main/java/com/gymmanagement/api/member/service/MemberService.java` (hàm `accountStatusSpecification`, dòng ~265):
  ```java
  private Specification<Member> accountStatusSpecification(AccountStatus status) {
      return (root, query, builder) -> {
          var account = root.join("account");
          return switch (status) {
              case ACTIVE -> builder.and(
                      builder.isTrue(account.get("enabled")),
                      builder.isFalse(account.get("locked")));
              case LOCKED -> builder.or(
                      builder.isFalse(account.get("enabled")),
                      builder.isTrue(account.get("locked")));
          };
      };
  }
  ```
  - Tại `src/main/java/com/gymmanagement/api/membership/service/MemberSubscriptionService.java`: inject thêm `AppUserRepository` (vốn thuộc ranh giới được phép ở tầng Service giống `MembershipPackageService`) và thêm overload nhận `UUID createdByAccountId`:
  ```java
  // Thêm field AppUserRepository userRepository vào constructor của MemberSubscriptionService
  // và bổ sung overload:
  @Transactional
  public MemberSubscriptionResponse createSubscription(
          UUID memberId,
          UUID packageId,
          LocalDate startDate,
          UUID createdByAccountId) {
      AppUser createdBy = createdByAccountId == null
              ? null
              : userRepository.findById(createdByAccountId)
                      .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản nhân viên thực hiện"));
      return createSubscription(memberId, packageId, startDate, createdBy);
  }
  ```
  - **Guide:**
    - Ở `MemberService`, gọi `root.join("account")` 2 lần trong cùng một biểu thức Criteria khiến Hibernate tạo ra 2 bí danh bảng `JOIN app_users a1_0 ... JOIN app_users a2_0` giống hệt nhau. Gộp vào 1 biến `var account` giúp câu SQL sạch và tối ưu hơn trên MySQL.
    - Overload `createSubscription(..., UUID createdByAccountId)` ở `MemberSubscriptionService` giúp ở Step 5, `GymApiMemberClient` chỉ cần truyền `UUID` từ `GymApiPrincipal` sang Service mà không phải tự chọc vào `AppUserRepository`, giữ sạch ranh giới module.

---

## Step 4: Tối ưu Trang chủ (`COUNT`), Read-Only Transaction, Database Index & Cấu hình Hibernate

- [x] **4.1 Tối ưu truy vấn Trang chủ & bật `readOnly = true` cho Dashboard Vận hành**
  - Tại `src/main/java/com/gymmanagement/api/attendance/repository/TrainerCheckInRecordRepository.java`, thêm 2 hàm đếm nhanh:
  ```java
  long countByCheckInTimeBetween(Instant from, Instant to);
  long countByCheckInTimeBetweenAndCheckOutTimeIsNull(Instant from, Instant to);
  ```
  - Tại `src/main/java/com/gymmanagement/api/attendance/service/CheckInService.java`:
    1. Đổi `@Transactional` (dòng 85) trên `getOperationsDashboard(...)` thành `@Transactional(readOnly = true)`.
    2. Bổ sung hàm thống kê nhẹ `getTodaySummaryStats(LocalDate date)` dùng thuần câu lệnh `COUNT(*)` trên Index:
    ```java
    @Transactional(readOnly = true)
    public OperationalStatsResponse getTodaySummaryStats(LocalDate date) {
        LocalDate targetDate = (date != null) ? date : LocalDate.now(VIETNAM);
        Instant dayStart = targetDate.atStartOfDay(VIETNAM).toInstant();
        Instant dayEnd = targetDate.plusDays(1).atStartOfDay(VIETNAM).toInstant();

        long memberTotal = checkInRecordRepository.countByCheckInTimeBetween(dayStart, dayEnd);
        long trainerTotal = trainerCheckInRecordRepository.countByCheckInTimeBetween(dayStart, dayEnd);
        long todayCheckIns = memberTotal + trainerTotal;

        long memberInside = checkInRecordRepository.countByCheckInTimeBetweenAndCheckOutTimeIsNull(dayStart, dayEnd);
        long trainerInside = trainerCheckInRecordRepository.countByCheckInTimeBetweenAndCheckOutTimeIsNull(dayStart, dayEnd);
        long currentlyInGym = memberInside + trainerInside;
        long todayCheckOuts = Math.max(0, todayCheckIns - currentlyInGym);

        int occupancyPercent = (int) Math.min(100, Math.round((double) currentlyInGym * 100 / DEFAULT_CAPACITY_LIMIT));
        String occupancyStatus = occupancyPercent < 45 ? "Thông thoáng"
                : (occupancyPercent < 75 ? "Bình thường" : (occupancyPercent < 90 ? "Đông đúc" : "Quá tải"));
        String occupancyStatusCss = occupancyPercent < 75 ? "status-active"
                : (occupancyPercent < 90 ? "status-on-hold" : "status-locked");

        return new OperationalStatsResponse(
                currentlyInGym, todayCheckIns, todayCheckOuts,
                DEFAULT_CAPACITY_LIMIT, occupancyPercent, occupancyStatus, occupancyStatusCss,
                "17:00 - 19:00", 0);
    }
    ```
  - **Guide:**
    - Khi method chỉ đọc dữ liệu mà gắn `@Transactional` thường (mặc định `readOnly = false`), Hibernate phải sao lưu bản chụp (snapshot) của hàng trăm entity vào bộ nhớ Persistence Context và quét so sánh từng trường (dirty-checking) trước khi đóng transaction. Chuyển sang `readOnly = true` tắt hoàn toàn bước này và báo cho JDBC driver tối ưu luồng đọc.
    - Trang chủ `templates/index.html` thực chất chỉ hiển thị duy nhất `${opsStats.todayCheckIns()}`. Dùng `getTodaySummaryStats` chỉ chạy `SELECT COUNT(*)` trực tiếp trên Index thời gian thay vì kéo hàng trăm dòng entity kèm 5 bảng `JOIN` lên RAM!

- [x] **4.2 Bổ sung `@Index` vật lý cho `CheckInRecord.java` và `BodyMeasurement.java`**
  - Tại `src/main/java/com/gymmanagement/api/attendance/entity/CheckInRecord.java`:
  ```java
  import jakarta.persistence.Index;
  // ...
  @Entity
  @Table(name = "check_in_records", indexes = {
          @Index(name = "idx_check_in_records_time", columnList = "check_in_time"),
          @Index(name = "idx_check_in_records_member_time", columnList = "member_id,check_in_time")
  })
  ```
  - Tại `src/main/java/com/gymmanagement/api/measurement/entity/BodyMeasurement.java`:
  ```java
  import jakarta.persistence.Index;
  // ...
  @Entity
  @Table(name = "body_measurements", indexes = {
          @Index(name = "idx_body_measurements_member_time", columnList = "member_id,measured_at")
  })
  ```
  - **Guide:** *(Lưu ý: Bảng `trainer_check_in_records` đã có sẵn `idx_trainer_check_in_time` nên không cần thêm).* Khi bảng `check_in_records` và `body_measurements` tăng lên hàng chục vạn dòng sau vài năm vận hành, 3 chỉ mục này đảm bảo cả truy vấn lọc theo ngày (`check_in_time BETWEEN ...`) lẫn lịch sử của từng hội viên (`WHERE member_id = ? ORDER BY ... DESC`) luôn đạt tốc độ mili-giây mà không cần sort tạm (`Using filesort`) trên MySQL.

- [x] **4.3 Cấu hình Lưới an toàn `default_batch_fetch_size` & Thymeleaf Cache**
  - Trong `src/main/resources/application.yml`, cập nhật mục `spring.thymeleaf` và `spring.jpa`:
  ```yaml
    thymeleaf:
      cache: ${THYMELEAF_CACHE:true}

    jpa:
      hibernate:
        ddl-auto: update
      open-in-view: false
      properties:
        hibernate:
          default_batch_fetch_size: 30
          jdbc:
            time_zone: UTC
  ```
  - Trong `src/main/resources/application-dev.yml` và `src/main/resources/application-local.yml`, thêm cấu hình tắt cache Thymeleaf khi dev ở máy cá nhân:
  ```yaml
  spring:
    thymeleaf:
      cache: false
  ```
  - **Guide:**
    - **`hibernate.default_batch_fetch_size: 30` là chốt chặn an toàn cực kỳ giá trị về lâu dài:** Giả sử sau này có thành viên mới viết thêm tính năng mới có quan hệ `LAZY` mà quên gắn `@EntityGraph`, thay vì bắn 100 câu SQL lẻ (`N+1`), Hibernate sẽ tự động gom các ID chưa nạp thành câu lệnh `WHERE id IN (?, ?, ..., ?)` (tối đa 30 ID mỗi mẻ), giảm 30 lần số lượt round-trip tới Cloud DB!
    - Đặt `THYMELEAF_CACHE:true` làm mặc định cho môi trường chạy thật/production giúp server biên dịch cây DOM Thymeleaf đúng 1 lần vào RAM, trong khi profile `dev`/`local` vẫn giữ `cache: false` để sửa giao diện HTML thấy ngay.

---

## Step 5: Loại bỏ Anti-Pattern Loopback HTTP (`RestClient`) sang Giao tiếp In-Process chuẩn Modular Monolith

- [x] **5.1 Chuyển `GymApiAuthenticationProvider.java` & `AdminTokenRevocationHandler.java` sang gọi trực tiếp `AuthService`**
  - Cập nhật `src/main/java/com/gymmanagement/api/admin/security/GymApiAuthenticationProvider.java`:
  ```java
  package com.gymmanagement.api.admin.security;

  import com.gymmanagement.api.auth.dto.LoginRequest;
  import com.gymmanagement.api.auth.dto.LoginResponse;
  import com.gymmanagement.api.auth.service.AuthService;
  import com.gymmanagement.api.auth.service.AuthenticationFailedException;
  import com.gymmanagement.api.shared.security.JwtService;
  import java.util.List;
  import org.springframework.security.authentication.AuthenticationProvider;
  import org.springframework.security.authentication.BadCredentialsException;
  import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
  import org.springframework.security.core.Authentication;
  import org.springframework.security.core.AuthenticationException;
  import org.springframework.security.core.authority.SimpleGrantedAuthority;
  import org.springframework.stereotype.Component;

  @Component
  public class GymApiAuthenticationProvider implements AuthenticationProvider {
      private static final String ADMIN = "ADMIN";
      private static final String RECEPTIONIST = "RECEPTIONIST";

      private final AuthService authService;
      private final JwtService jwtService;

      public GymApiAuthenticationProvider(AuthService authService, JwtService jwtService) {
          this.authService = authService;
          this.jwtService = jwtService;
      }

      @Override
      public Authentication authenticate(Authentication authentication) throws AuthenticationException {
          String phone = authentication.getName() == null ? "" : authentication.getName().trim();
          String password = authentication.getCredentials() == null ? "" : authentication.getCredentials().toString();

          LoginResponse response;
          try {
              response = authService.login(new LoginRequest(phone, password));
          } catch (AuthenticationFailedException | IllegalArgumentException exception) {
              String message = exception.getMessage();
              throw new BadCredentialsException(
                      (message == null || message.isBlank())
                              ? "Số điện thoại hoặc mật khẩu không đúng." : message,
                      exception);
          }

          String role = response.user().role().name();
          if (!ADMIN.equals(role) && !RECEPTIONIST.equals(role)) {
              throw new BadCredentialsException("Tài khoản không có quyền truy cập hệ thống quản trị.");
          }

          GymApiPrincipal principal = new GymApiPrincipal(
                  response.user().id().toString(),
                  response.user().fullName(),
                  response.user().phone(),
                  response.user().email(),
                  role,
                  response.accessToken(),
                  response.refreshToken());
          principal.setCredentialVersion(jwtService.getCredentialVersion(
                  jwtService.parseAndValidate(response.accessToken(), JwtService.ACCESS_TOKEN)));
          return new UsernamePasswordAuthenticationToken(
                  principal,
                  null,
                  List.of(new SimpleGrantedAuthority("ROLE_" + role)));
      }

      @Override
      public boolean supports(Class<?> authentication) {
          return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
      }
  }
  ```
  - Cập nhật `src/main/java/com/gymmanagement/api/admin/security/AdminTokenRevocationHandler.java`:
  ```java
  package com.gymmanagement.api.admin.security;

  import com.gymmanagement.api.auth.dto.LogoutRequest;
  import com.gymmanagement.api.auth.service.AuthService;
  import jakarta.servlet.http.HttpServletRequest;
  import jakarta.servlet.http.HttpServletResponse;
  import org.slf4j.Logger;
  import org.slf4j.LoggerFactory;
  import org.springframework.security.core.Authentication;
  import org.springframework.security.web.authentication.logout.LogoutHandler;
  import org.springframework.stereotype.Component;

  @Component
  public class AdminTokenRevocationHandler implements LogoutHandler {
      private static final Logger log = LoggerFactory.getLogger(AdminTokenRevocationHandler.class);

      private final AuthService authService;

      public AdminTokenRevocationHandler(AuthService authService) {
          this.authService = authService;
      }

      @Override
      public void logout(HttpServletRequest request,
                         HttpServletResponse response,
                         Authentication authentication) {
          if (authentication == null
                  || !(authentication.getPrincipal() instanceof GymApiPrincipal principal)) {
              return;
          }
          try {
              if (principal.refreshToken() != null && !principal.refreshToken().isBlank()) {
                  authService.logout(new LogoutRequest(principal.refreshToken()));
              }
              log.debug("Revoked refresh token for admin user {}", principal.phone());
          } catch (RuntimeException exception) {
              log.warn("Failed to revoke refresh token for admin user {}: {}",
                      principal.phone(), exception.getMessage());
          }
      }
  }
  ```
  - **Guide:** Đăng nhập và đăng xuất trên Web Admin giờ gọi thẳng `AuthService` trong cùng tiến trình — không còn phụ thuộc biến cấu hình `GYM_API_BASE_URL` (tránh lỗi đổi port chạy server làm sập trang đăng nhập Admin) và giảm ngay 1 vòng HTTP lúc đăng nhập/đăng xuất.

- [x] **5.2 Tái cấu trúc `GymApiMemberClient.java` sang gọi In-Process các Application `@Service`** (`src/main/java/com/gymmanagement/api/admin/member/GymApiMemberClient.java`)
  - **Nguyên tắc vàng:** Giữ nguyên **100% tên class, chữ ký của toàn bộ các public methods và toàn bộ các `public record` View/Payload bên trong `GymApiMemberClient`**, đồng thời bổ sung thêm hàm mới `getTodayCheckInStats(GymApiPrincipal principal)` cho Trang chủ `HomeController`.
  - Thay phần inject `RestClient` + `ObjectMapper` bằng các Application `@Service` của từng module và `jakarta.validation.Validator`:
    - `MemberService` (`member`)
    - `MemberSubscriptionService`, `MemberHoldRequestService`, `MembershipPackageService` (`membership`)
    - `TrainerService` (`trainer`)
    - `ScheduleService`, `TrainingHistoryService`, `TrainerReviewService` (`booking`)
    - `CheckInService`, `TrainingReportService`, `QRCodeService` (`attendance`)
    - `BodyMeasurementService` (`measurement`)
    - `RevenueReportService` (`payment`)
    - `ReceptionistService` (`staff`)
    - `AuthService` (`auth`)
    - `Validator` (`jakarta.validation`)
  - **Mẫu khung chuyển đổi & xử lý ngoại lệ thống nhất bên trong `GymApiMemberClient.java`:**
  ```java
  private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

  private <T> T execute(Supplier<T> action) {
      try {
          return action.get();
      } catch (MemberClientException ex) {
          throw ex;
      } catch (ResourceNotFoundException | DuplicateResourceException
              | AuthenticationFailedException | IllegalArgumentException
              | IllegalStateException ex) {
          String message = ex.getMessage();
          throw new MemberClientException(
                  (message == null || message.isBlank()) ? "Không thể xử lý yêu cầu." : message, ex);
      } catch (RuntimeException ex) {
          throw new MemberClientException("Không thể xử lý yêu cầu.", ex);
      }
  }

  private void runExecute(Runnable action) {
      execute(() -> {
          action.run();
          return null;
      });
  }

  private <T> T validated(T requestDto) {
      Set<ConstraintViolation<T>> violations = validator.validate(requestDto);
      if (!violations.isEmpty()) {
          String msg = violations.iterator().next().getMessage();
          throw new MemberClientException(
                  (msg == null || msg.isBlank()) ? "Dữ liệu đầu vào không hợp lệ." : msg, null);
      }
      return requestDto;
  }

  private UUID parseUuid(String raw, String errorMessage) {
      if (raw == null || raw.isBlank()) {
          throw new IllegalArgumentException(errorMessage);
      }
      try {
          return UUID.fromString(raw.trim());
      } catch (IllegalArgumentException ex) {
          throw new IllegalArgumentException(errorMessage, ex);
      }
  }
  ```
  - **Ánh xạ cụ thể từng nhóm nghiệp vụ trong `GymApiMemberClient`:**
    1. **Hội viên (`findAll`, `findById`, `findByPhone`, `create`, `update`, `updateActiveStatus`, `updateLockedStatus`):**
       - Parse `AccountStatus` / `MembershipStatus` từ chuỗi (nếu khác rỗng), gọi `memberService.findAll(query, accStatus, memStatus, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt")))` rồi map `Page<MemberResponse>` sang `MemberPage`.
       - Khi `create` / `update`: chuyển `MemberPayload` (parse `Gender` nếu có) sang `validated(new CreateMemberRequest(...))` / `validated(new UpdateMemberRequest(...))` rồi gọi `memberService.createMember(...)` / `memberService.updateMember(...)`.
    2. **Gói tập, Đăng ký gói, Bảo lưu, Check-in & Chỉ số của hội viên:**
       - `findSubscriptions` $\rightarrow$ `subscriptionService.findAllByMember(memberUuid)` $\rightarrow$ map sang `SubscriptionView`.
       - `createSubscription` $\rightarrow$ `validated(new CreateSubscriptionRequest(...))` $\rightarrow$ `subscriptionService.createSubscription(memberUuid, packageUuid, payload.startDate(), principalUuid(principal))`.
       - `endHoldEarly` $\rightarrow$ `holdRequestService.endHoldEarly(memberUuid)`.
       - `findCheckIns` $\rightarrow$ `checkInService.findByMember(memberUuid)` $\rightarrow$ map sang `CheckInView`.
       - `findMeasurements` $\rightarrow$ `measurementService.findByMember(memberUuid)` $\rightarrow$ map sang `MeasurementView`.
       - `findPackages`, `findPackage`, `createPackage`, `updatePackage`, `updatePackageStatus` $\rightarrow$ dùng `validated(new MembershipPackageRequest(...))` / `validated(new MembershipPackageStatusRequest(...))` gọi `packageService`.
    3. **Huấn luyện viên & Lịch PT (`findTrainers`, `findTrainer`, `createTrainer`, `updateTrainer`, `updateTrainerActiveStatus`, `weeklySchedule`, `dailySchedule`, `rangeSchedule`, `getScheduleDetail`):**
       - Gọi thẳng `trainerService` và `scheduleService` (parse `LocalDate` với fallback `LocalDate.now(VIETNAM)` giống `ScheduleController`).
    4. **Vận hành, Báo cáo & Quét QR (`getOperationsDashboard`, `getTodayCheckInStats`, `getTrainingHistory`, `getMonthlyTrainingReport`, `getRevenueReport`, `getTrainerReviews`, `getTrainerReview`, `manualCheckIn`, `scanAccessQr`):**
       - `getTodayCheckInStats(GymApiPrincipal principal)` $\rightarrow$ gọi `checkInService.getTodaySummaryStats(LocalDate.now(VIETNAM))` và map sang `OperationalStatsView`.
       - `scanAccessQr` $\rightarrow$ bắt `IllegalStateException | ResourceNotFoundException` từ `qrCodeService.processTurnstileCheckIn(...)` và trả `new AccessScanView(false, e.getMessage(), null, null, false, false)` (giống hệt `TurnstileController`).
    5. **Lễ tân & Đổi mật khẩu (`findReceptionists`, `findReceptionist`, `createReceptionist`, `updateReceptionist`, `updateReceptionistStatus`, `resetReceptionistPassword`, `changePassword`):**
       - Gọi thẳng `receptionistService` (với `validated(payload)`) và `authService.changePassword(principalUuid(principal), validated(payload))`.
  - **Guide:**
    - Nhờ `execute(...)` và `validated(...)`, mọi thông báo lỗi tiếng Việt (như trùng SĐT, trùng mã gói, sai mật khẩu hiện tại, sai khoảng ngày báo cáo) vẫn được chuyển thành `MemberClientException` để các Admin Controller bắt và hiển thị lên giao diện y hệt như cũ!
    - Đặc biệt ở trang **Chi tiết Hội viên (`/{portal}/members/{id}`)**: trước đây tốn 1 câu SQL ở `PortalAccountGuard` + **5 vòng HTTP nối tiếp nhau** + **5 câu SQL kiểm tra lại JWT** + hàng chục câu N+1; nay toàn bộ chạy thẳng trong bộ nhớ JVM chỉ với vài câu SQL `O(1)` gọn nhẹ!
    - Toàn bộ các `@WebMvcTest` (`ScheduleManagementTest`, `ReceptionistPortalTest`, `ReportsManagementControllerTest`) dùng `@MockitoBean GymApiMemberClient` nên **không bị ảnh hưởng bất kỳ dòng nào**.

- [x] **5.3 Cập nhật `HomeController.java` dùng hàm thống kê nhẹ & dọn gọn `GymApiClientConfig.java`**
  - Tại `src/main/java/com/gymmanagement/api/admin/controller/HomeController.java` (trong cả 2 hàm `admin(...)` và `staff(...)`), đổi sang gọi `getTodayCheckInStats`:
  ```java
  try {
      var stats = client.getTodayCheckInStats(principal);
      if (stats != null) {
          model.addAttribute("opsStats", stats);
      }
  } catch (Exception ignored) {
      // Dashboard can still render even if operations service has error
  }
  ```
  - Kiểm tra `GymApiClientConfig.java`: nếu không còn class nào trong dự án inject bean `gymApiRestClient`, có thể xóa `GymApiClientConfig.java` (hoặc giữ lại nếu muốn dùng cho mục đích khác, nhưng toàn bộ Admin Web đã độc lập hoàn toàn khỏi Loopback HTTP).
  - **Guide:** Kiểm tra `if (stats != null)` trước `model.addAttribute` đảm bảo trong các unit test mock `GymApiMemberClient` chưa stub hàm mới (`client.getTodayCheckInStats(...)` trả về `null`), Thymeleaf vẫn render nhánh mặc định mượt mà, không bị lỗi.

---

## Step 6: Viết Integration Test Khóa Trần Số Câu SQL (`AdminQueryPerformanceTest`) & Kiểm Thử Toàn Diện

- [x] **6.1 Tạo mới `AdminQueryPerformanceTest.java`** (`src/test/java/com/gymmanagement/api/admin/AdminQueryPerformanceTest.java`)
  - Kích hoạt `spring.jpa.properties.hibernate.generate_statistics=true` trên môi trường test H2, nạp dữ liệu mẫu đủ lớn (VD: **8 PT, 10 Hội viên, 16 Booking + TrainingSession + Review, 15 CheckInRecord, 12 BodyMeasurement**), gọi `entityManager.flush(); entityManager.clear();` để xóa sạch bộ đệm L1 Cache trước khi đo, sau đó khóa cứng số câu SQL được phép chạy:
  ```java
  package com.gymmanagement.api.admin;

  import static org.assertj.core.api.Assertions.assertThat;

  import com.gymmanagement.api.attendance.entity.CheckInRecord;
  import com.gymmanagement.api.attendance.repository.CheckInRecordRepository;
  import com.gymmanagement.api.attendance.service.CheckInService;
  import com.gymmanagement.api.auth.entity.AppUser;
  import com.gymmanagement.api.auth.entity.UserRole;
  import com.gymmanagement.api.auth.repository.AppUserRepository;
  import com.gymmanagement.api.booking.entity.Booking;
  import com.gymmanagement.api.booking.entity.PTAvailability;
  import com.gymmanagement.api.booking.entity.Review;
  import com.gymmanagement.api.booking.entity.TrainingSession;
  import com.gymmanagement.api.booking.repository.BookingRepository;
  import com.gymmanagement.api.booking.repository.PTAvailabilityRepository;
  import com.gymmanagement.api.booking.repository.ReviewRepository;
  import com.gymmanagement.api.booking.repository.TrainingSessionRepository;
  import com.gymmanagement.api.booking.service.ScheduleService;
  import com.gymmanagement.api.booking.service.TrainerReviewService;
  import com.gymmanagement.api.booking.service.TrainingHistoryService;
  import com.gymmanagement.api.measurement.entity.BodyMeasurement;
  import com.gymmanagement.api.measurement.repository.BodyMeasurementRepository;
  import com.gymmanagement.api.measurement.service.BodyMeasurementService;
  import com.gymmanagement.api.member.entity.Gender;
  import com.gymmanagement.api.member.entity.Member;
  import com.gymmanagement.api.member.repository.MemberRepository;
  import com.gymmanagement.api.member.service.MemberService;
  import com.gymmanagement.api.membership.entity.MemberSubscription;
  import com.gymmanagement.api.membership.entity.MembershipPackage;
  import com.gymmanagement.api.membership.entity.SubscriptionStatus;
  import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
  import com.gymmanagement.api.membership.repository.MembershipPackageRepository;
  import com.gymmanagement.api.staff.entity.Receptionist;
  import com.gymmanagement.api.staff.repository.ReceptionistRepository;
  import com.gymmanagement.api.trainer.entity.Trainer;
  import com.gymmanagement.api.trainer.repository.TrainerRepository;
  import com.gymmanagement.api.trainer.service.TrainerService;
  import jakarta.persistence.EntityManager;
  import jakarta.persistence.EntityManagerFactory;
  import java.math.BigDecimal;
  import java.time.Instant;
  import java.time.LocalDate;
  import java.time.ZoneId;
  import java.time.temporal.ChronoUnit;
  import java.util.ArrayList;
  import java.util.List;
  import org.hibernate.SessionFactory;
  import org.hibernate.stat.Statistics;
  import org.junit.jupiter.api.BeforeEach;
  import org.junit.jupiter.api.Test;
  import org.springframework.beans.factory.annotation.Autowired;
  import org.springframework.boot.test.context.SpringBootTest;
  import org.springframework.data.domain.PageRequest;
  import org.springframework.test.context.TestPropertySource;
  import org.springframework.transaction.annotation.Transactional;

  @SpringBootTest
  @Transactional
  @TestPropertySource(properties = {
          "spring.datasource.url=jdbc:h2:mem:nplus1test;MODE=MySQL;DB_CLOSE_DELAY=-1",
          "spring.datasource.driver-class-name=org.h2.Driver",
          "spring.datasource.username=sa",
          "spring.datasource.password=",
          "spring.jpa.hibernate.ddl-auto=create-drop",
          "spring.jpa.properties.hibernate.generate_statistics=true",
          "auth.demo-seed.enabled=false",
          "auth.bootstrap-admin.enabled=false"
  })
  class AdminQueryPerformanceTest {

      @Autowired EntityManager entityManager;
      @Autowired EntityManagerFactory entityManagerFactory;

      @Autowired TrainerService trainerService;
      @Autowired TrainingHistoryService trainingHistoryService;
      @Autowired TrainerReviewService trainerReviewService;
      @Autowired ScheduleService scheduleService;
      @Autowired CheckInService checkInService;
      @Autowired BodyMeasurementService bodyMeasurementService;
      @Autowired MemberService memberService;

      @Autowired AppUserRepository userRepository;
      @Autowired TrainerRepository trainerRepository;
      @Autowired ReceptionistRepository receptionistRepository;
      @Autowired MemberRepository memberRepository;
      @Autowired MembershipPackageRepository packageRepository;
      @Autowired MemberSubscriptionRepository subscriptionRepository;
      @Autowired PTAvailabilityRepository availabilityRepository;
      @Autowired BookingRepository bookingRepository;
      @Autowired TrainingSessionRepository sessionRepository;
      @Autowired ReviewRepository reviewRepository;
      @Autowired CheckInRecordRepository checkInRepository;
      @Autowired BodyMeasurementRepository measurementRepository;

      private Statistics stats;
      private Member sampleMember;
      private LocalDate today;

      @BeforeEach
      void setUp() {
          stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
          today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
          seedDataset();
          entityManager.flush();
          entityManager.clear();
          stats.clear();
      }

      @Test
      void trainerListExecutesConstantQueriesRegardlessOfTrainerCount() {
          stats.clear();
          var trainers = trainerService.findAll();
          assertThat(trainers).hasSizeGreaterThanOrEqualTo(8);
          // Chỉ tối đa 2 câu SQL: 1 lấy Trainer+Account, 1 GROUP BY tính sao Review (thay vì 1 + 2*8 = 17 câu!)
          assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
      }

      @Test
      void trainingHistoryExecutesConstantQueriesRegardlessOfBookingCount() {
          stats.clear();
          var history = trainingHistoryService.findAll(null, null, null, null, null);
          assertThat(history.sessions()).hasSizeGreaterThanOrEqualTo(12);
          // Chỉ tối đa 3 câu SQL: 1 lấy Bookings, 1 batch TrainingSessions, 1 batch Active Booking Counts
          assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(3);
      }

      @Test
      void memberDetailCheckInsAndMeasurementsAvoidNPlusOne() {
          stats.clear();
          var checkIns = checkInService.findByMember(sampleMember.getId());
          assertThat(checkIns).hasSizeGreaterThanOrEqualTo(5);
          assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

          entityManager.clear();
          stats.clear();
          var measurements = bodyMeasurementService.findByMember(sampleMember.getId());
          assertThat(measurements).hasSizeGreaterThanOrEqualTo(5);
          assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
      }

      @Test
      void operationsDashboardAndHomeSummaryAvoidNPlusOne() {
          stats.clear();
          var summary = checkInService.getTodaySummaryStats(today);
          assertThat(summary.todayCheckIns()).isGreaterThanOrEqualTo(10);
          // Chỉ dùng COUNT nhẹ trên 2 bảng check-in
          assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(4);

          entityManager.clear();
          stats.clear();
          var dashboard = checkInService.getOperationsDashboard(today, null, null, null);
          assertThat(dashboard.logs()).hasSizeGreaterThanOrEqualTo(10);
          // 1 câu cho CheckInRecord (đã JOIN FETCH đủ member, package, receptionist.account) + 1 câu cho TrainerCheckInRecord
          assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
      }

      @Test
      void trainerReviewsAndMemberListAvoidNPlusOne() {
          stats.clear();
          var reviews = trainerReviewService.findAll(null, null, null);
          assertThat(reviews.reviews()).hasSizeGreaterThanOrEqualTo(6);
          assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

          entityManager.clear();
          stats.clear();
          var memberPage = memberService.findAll(null, null, null, PageRequest.of(0, 15));
          assertThat(memberPage.getContent()).hasSizeGreaterThanOrEqualTo(8);
          // 1 câu lấy Page<Member> (+ tối đa 1 câu count phân trang) + 1 câu batch lấy gói hiện tại
          assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(3);
      }

      // Hàm seedDataset() khởi tạo 8 PT, 2 Lễ tân, 8 Hội viên, 2 Gói tập,
      // 12 Booking (đủ trạng thái COMPLETED/CONFIRMED), TrainingSession, Review,
      // 10 CheckInRecord thủ công do nhiều lễ tân thực hiện và 6 BodyMeasurement do nhiều PT nhập.
      private void seedDataset() {
          // ... triển khai chi tiết tạo dữ liệu test sạch trong file test
      }
  }
  ```
  - **Guide:**
    - Việc gọi `entityManager.flush(); entityManager.clear(); stats.clear();` trước mỗi phép đo là **bắt buộc**: nếu không `clear()` Persistence Context, các entity vừa `save()` trong `setUp()` vẫn nằm sẵn trong RAM (First-Level Cache) khiến Hibernate không bắn câu `SELECT` nào và làm kết quả test "xanh giả"!
    - Đây chính là "bảo hiểm dài hạn" cho dự án: bất kỳ lập trình viên nào sau này vô tình sửa Entity/DTO gây ra N+1 sẽ làm `stats.getPrepareStatementCount()` vọt lên 10–20 câu và làm test fail ngay lập tức.

- [x] **6.2 Chạy toàn bộ bộ kiểm thử tự động của dự án:**
  ```powershell
  .\mvnw.cmd -f backend/gym-api/pom.xml test "-Dtest=AdminQueryPerformanceTest,ReportsManagementControllerTest,ScheduleManagementTest,BookingRulesTest,ScheduleServiceTest,ChatServiceTest,HoldRequestLifecycleTest,RealtimeNotificationTest,WebSocketRealtimeIntegrationTest,RevenueReportServiceTest,ReceptionistAuthenticationTest"
  ```
  - **Kết quả đạt được:** Toàn bộ **40/40 tests** (bao gồm **6/6** bài kiểm thử khóa trần câu SQL trong `AdminQueryPerformanceTest`) **BUILD SUCCESS (0 failures, 0 errors)**. *(Lưu ý giống `FixBug_DuyetBaoLuu/checklist.md`: nhóm `ReceptionistPortalTest`/`ReceptionistPersistenceTest`/`ReceptionistServiceTest` đang fail sẵn từ trước do thay đổi bỏ ô nhập `employeeCode` `LT-xxx` trên giao diện lễ tân).*

- [ ] **6.3 Kiểm thử thủ công trên trình duyệt (End-to-End):**
  1. Khởi động ứng dụng: `.\mvnw.cmd -f backend/gym-api/pom.xml spring-boot:run`
  2. Đăng nhập tài khoản Admin tại `http://localhost:8081/login` và lần lượt bấm chuyển nhanh qua các trang:
     - `/admin` (Trang chủ)
     - `/admin/members` $\rightarrow$ bấm vào 1 hội viên xem `/admin/members/{id}`
     - `/admin/trainers` $\rightarrow$ bấm vào 1 PT xem `/admin/trainers/{id}`
     - `/admin/schedule` (thử lọc theo tên PT và khoảng ngày)
     - `/admin/operations` & `/admin/operations/training-history`
     - `/admin/trainer-reviews`
     - `/admin/reports/revenue`
     - `/admin/receptionists`
  3. *(Mẹo kiểm tra trực quan khi cần debug SQL trên môi trường local):* Có thể tạm truyền biến môi trường `--spring.jpa.show-sql=true` khi chạy thử để thấy mỗi lần bấm chuyển trang console chỉ in ra đúng 2–3 câu SQL gọn gàng thay vì hàng chục câu nối đuôi nhau như trước.
