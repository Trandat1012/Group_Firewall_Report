# Checklist & Hướng dẫn thực hiện Task: AD-04 – Admin Xem lịch PT

Tài liệu này cung cấp lộ trình thực hiện chi tiết từng bước (**step-by-step**), bám sát đặc tả Use Case **AD-04 – Xem lịch PT** và yêu cầu giao diện thực tế của dự án.

---

## 0. Bối cảnh, Phạm vi thống nhất & Mục tiêu

### Hiện trạng so với mong muốn

| Hạng mục | Hiện trạng hệ thống (`/admin/schedule`) | Hành vi mong muốn (AD-04) |
|---|---|---|
| **Hiển thị danh sách / bảng lịch** | Đang hiển thị gọn các trường: Khung giờ, Hội viên (Tên, SĐT, Avatar), PT (Tên, Avatar), Trạng thái theo chế độ Tuần / Ngày | **Giữ nguyên** các field gọn gàng đang chạy trên màn hình danh sách/bảng lịch; bổ sung hiển thị dạng bảng khi lọc theo khoảng thời gian và cho phép **bấm vào từng lịch để xem chi tiết** |
| **Xem chi tiết 1 lịch PT (13 trường)** | Chưa có màn hình xem chi tiết; thiếu Mã lịch, Mã Member, Mã PT, Thời điểm đặt, Thời điểm xác nhận, Thời điểm hủy, Lý do hủy | Bấm vào 1 lịch mở trang **Chi tiết lịch PT (`/admin/schedule/{bookingId}`)** hiển thị rõ đủ **13 trường**, kèm nút **`← Quay lại danh sách lịch`** giữ nguyên bộ lọc trước đó |
| **Tìm kiếm theo Tên hoặc Mã PT** | Chưa có ô nhập từ khóa (chỉ có dropdown chọn PT) | Bổ sung ô tìm kiếm `keyword` cho phép gõ **Tên PT** (có dấu / không dấu) hoặc **Mã PT** (`PT-...`), vẫn giữ dropdown hiện có để kết hợp linh hoạt |
| **Lọc theo Ngày tập & Khoảng thời gian** | `date` đang ẩn (`hidden`), chỉ bấm lùi/tiến từng ngày/tuần; chưa có lọc `Từ ngày – Đến ngày` | Cho phép chọn trực tiếp **Ngày tập (`date`)** trên Date Picker và lọc theo **Khoảng thời gian (`fromDate` – `toDate`)** |
| **Quyền hạn & Giới hạn (Read-Only)** | API sửa/xác nhận/hủy lịch đã chặn Admin, nhưng route web đang mở `/{portal:admin\|staff}/schedule` gây lỗi 403 nửa vời nếu Lễ tân vào `/staff/schedule`; tiêu đề ghi *"Quản lý lịch tập"* | Khóa chặt `/admin/schedule/**` và `/api/v1/schedule/**` chỉ cho `ADMIN`; giữ nguyên 100% **chỉ xem (Read-Only)**; chuẩn hóa câu chữ tiêu đề sang *"Xem lịch PT"* |

### Các rủi ro kỹ thuật đã được xử lý sẵn trong Checklist

1. **Lệch 7 tiếng khi hiển thị `Instant` trên Docker / AWS ECS:** Thymeleaf `#temporals.format(Instant, ...)` dùng múi giờ mặc định của JVM (trên container Linux là `UTC`). Trong **Step 1 & Step 2**, toàn bộ mốc thời gian (`scheduledStartAt`, `createdAt`, `confirmedAt`, `cancelledAt`, `rejectedAt`) được quy đổi sẵn sang `LocalDate` / `LocalTime` / `LocalDateTime` theo `ZoneId.of("Asia/Ho_Chi_Minh")` ngay tại `ScheduleService`.
2. **Lỗi double-encoding `%25` khi tìm kiếm tên PT tiếng Việt có dấu:** Nếu gọi `UriComponentsBuilder...encode().toUriString()` rồi truyền `String` vào `RestClient.get().uri(String)`, Spring sẽ mã hóa ký tự `%` thêm lần nữa làm hỏng từ khóa tiếng Việt. Trong **Step 4**, ta truyền đối tượng `java.net.URI` (`.build().encode().toUri()`) để mã hóa UTF-8 đúng 1 lần duy nhất.
3. **Lỗi N+1 Query / `LazyInitializationException` khi xem chi tiết:** Các quan hệ `member`, `trainer`, `trainer.account`, `cancelledBy` trong `Booking` đều là `FetchType.LAZY`. **Step 1.1** bổ sung `@EntityGraph` tải trọn gói trong 1 câu SQL.
4. **Phân biệt Lịch bị Hủy (`CANCELLED_*`) và Lịch bị PT Từ chối (`REJECTED`):** Trong `Booking.java`, khi Member/PT hủy thì lưu vào `cancelledAt` + `cancelReason`; khi PT từ chối yêu cầu đặt lịch thì lưu vào `rejectedAt` + `rejectionReason`. **Step 2.4 & Step 7** xử lý hiển thị rõ cho cả hai trường hợp để Admin không bị khuyết lý do.
5. **Chống lỗi `500` khi sai định dạng UUID & chống Open Redirect ở nút Quay lại:** **Step 3.4** bắt lỗi định dạng `bookingId` trả `400 Bad Request` thân thiện; **Step 5.3** kiểm tra tham số `back` chỉ chấp nhận đường dẫn nội bộ bắt đầu bằng `/admin/schedule`.

### Luồng hoạt động tổng quát

```mermaid
sequenceDiagram
    participant Admin as Admin (Trình duyệt)
    participant Web as ScheduleManagementController
    participant Client as GymApiMemberClient
    participant API as ScheduleController (/api/v1/schedule)
    participant Svc as ScheduleService
    participant DB as MySQL (bookings, members, trainers)

    Admin->>Web: 1. Truy cập /admin/schedule (kèm keyword / date / fromDate-toDate)
    Web->>Client: Gọi weeklySchedule / dailySchedule / rangeSchedule
    Client->>API: GET /api/v1/schedule/{weekly|daily|range} (Bearer JWT)
    API->>Svc: Truy vấn & lọc theo Tên/Mã PT, Ngày tập, Khoảng thời gian
    Svc->>DB: SELECT bookings JOIN member, trainer, account
    Svc-->>Web: ScheduleResponse (giữ gọn các field danh sách)
    Web-->>Admin: 2. Hiển thị bảng lịch (Tuần / Ngày / Khoảng thời gian)
    Admin->>Web: 3. Bấm vào 1 lịch PT -> GET /admin/schedule/{bookingId}?back=...
    Web->>Client: getScheduleDetail(bookingId)
    Client->>API: GET /api/v1/schedule/{bookingId}
    API->>Svc: getBookingDetail(bookingId) -> map đủ 13 trường AD-04
    Svc-->>Web: ScheduleDetailResponse (Read-Only)
    Web-->>Admin: 4. Hiển thị 13 trường chi tiết + bấm "← Quay lại danh sách lịch"
```

### Danh sách các file sẽ tác động

| Tầng | Đường dẫn file (trong `backend/gym-api`) | Thao tác |
|---|---|---|
| Repository | `src/main/java/com/gymmanagement/api/booking/repository/BookingRepository.java` | Sửa |
| DTO | `src/main/java/com/gymmanagement/api/booking/dto/ScheduleDtos.java` | Sửa |
| Service | `src/main/java/com/gymmanagement/api/booking/service/ScheduleService.java` | Sửa |
| REST API | `src/main/java/com/gymmanagement/api/booking/controller/ScheduleController.java` | Sửa |
| Web Client | `src/main/java/com/gymmanagement/api/admin/member/GymApiMemberClient.java` | Sửa |
| Web MVC | `src/main/java/com/gymmanagement/api/admin/controller/ScheduleManagementController.java` | Sửa |
| Giao diện (List) | `src/main/resources/templates/schedule/index.html` | Sửa |
| Giao diện (Detail) | `src/main/resources/templates/schedule/detail.html` | **Tạo mới** |
| Kiểm thử | `src/test/java/com/gymmanagement/api/admin/controller/ScheduleManagementTest.java` | **Tạo mới** |

---

## Step 1: Bổ sung truy vấn Repository và định nghĩa DTO Chi tiết lịch PT

- [x] **1.1 Cập nhật `BookingRepository.java`** (`src/main/java/com/gymmanagement/api/booking/repository/BookingRepository.java`)
  - Thêm các hàm truy vấn có gắn `@EntityGraph` cho xem chi tiết 1 lịch và lọc mở một đầu thời gian (`fromDate` hoặc `toDate` độc lập):
  ```java
  import java.util.Optional;
  // ... giữ nguyên các import cũ

  @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
          "subscription", "subscription.membershipPackage", "availability", "cancelledBy"})
  Optional<Booking> findWithDetailsById(UUID id);

  @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
          "subscription", "availability"})
  List<Booking> findByScheduledStartAtGreaterThanEqualOrderByScheduledStartAtAsc(Instant from);

  @EntityGraph(attributePaths = {"member", "member.account", "trainer", "trainer.account",
          "subscription", "availability"})
  List<Booking> findByScheduledStartAtLessThanOrderByScheduledStartAtAsc(Instant to);
  ```
  - **Guide:**
    - `BookingRepository` hiện đã có sẵn `findByScheduledStartAtBetweenOrderByScheduledStartAtAsc(Instant from, Instant to)`. Việc thêm 2 hàm `GreaterThanEqual` và `LessThan` giúp trường hợp Admin chỉ chọn *"Từ ngày"* (bỏ trống *"Đến ngày"*) hoặc chỉ chọn *"Đến ngày"* (bỏ trống *"Từ ngày"*) vẫn truy vấn trực tiếp ở tầng SQL thay vì phải load toàn bộ bảng `bookings` lên RAM.
    - `findWithDetailsById` nạp sẵn `member`, `trainer`, `trainer.account` trong cùng 1 lượt `LEFT JOIN FETCH`, đảm bảo gọi `member.getMemberCode()` và `trainer.getEmployeeCode()` không phát sinh thêm query phụ hay lỗi đóng session sớm.

- [x] **1.2 Mở rộng `ScheduleDtos.java`** (`src/main/java/com/gymmanagement/api/booking/dto/ScheduleDtos.java`)
  - Giữ nguyên toàn bộ `SlotEntry`, `TrainerRow`, `DayColumn`, `ScheduleResponse` hiện tại (để không làm xáo trộn các field đang hiển thị trên màn hình danh sách) và bổ sung thêm record `ScheduleDetailResponse` chứa đủ **13 trường của AD-04**:
  ```java
  import java.time.LocalDateTime;
  // ... giữ nguyên LocalDate, LocalTime, List

  /**
   * Detailed read-only view of a single PT booking for Admin (AD-04 section 3).
   */
  public record ScheduleDetailResponse(
          String bookingId,
          String bookingCode,         // 1. Mã lịch PT (VD: PTB-A1B2C3D4)
          String memberId,
          String memberName,          // 2. Tên Member
          String memberCode,          // 3. Mã Member (MEM-...)
          String memberPhone,
          String memberAvatarUrl,
          String trainerId,
          String trainerName,         // 4. Tên PT
          String trainerCode,         // 5. Mã PT (PT-...)
          String trainerPhone,
          String trainerAvatarUrl,
          LocalDate trainingDate,     // 6. Ngày tập
          LocalTime startTime,        // 7. Thời gian bắt đầu
          LocalTime endTime,          // 8. Thời gian kết thúc
          String status,
          String statusLabel,         // 9. Trạng thái lịch (nhãn tiếng Việt)
          String statusCss,
          LocalDateTime bookedAt,     // 10. Thời điểm đặt lịch
          LocalDateTime confirmedAt,  // 11. Thời điểm xác nhận (nullable)
          LocalDateTime cancelledAt,  // 12. Thời điểm hủy / từ chối (nullable)
          String cancelReason,        // 13. Lý do hủy / từ chối (nullable)
          boolean rejectedInsteadOfCancelled
  ) {}
  ```
  - **Guide:**
    - Bảng `bookings` dùng khóa chính `UUID` (`BaseEntity.id`), chưa có cột `booking_code`. Ta sinh mã hiển thị nhất quán theo quy ước `"PTB-" + id.substring(0, 8).toUpperCase()` ngay khi map DTO (tương tự quy ước `MEM-...` ở `Member` và `PT-...` ở `Trainer`), đồng thời giữ `bookingId` gốc để đối chiếu khi cần — hoàn toàn không cần chạy migration sửa bảng DB đang có dữ liệu.
    - Tất cả các trường ngày/giờ trong `ScheduleDetailResponse` đều dùng `LocalDate`, `LocalTime`, `LocalDateTime` thay vì `Instant` để cố định theo múi giờ Việt Nam (`Asia/Ho_Chi_Minh`).
    - Cờ phụ `rejectedInsteadOfCancelled` giúp giao diện biết trường hợp lịch ở trạng thái `REJECTED` (PT từ chối khi chưa xác nhận) để chú thích rõ bên cạnh thời điểm/lý do hủy nếu cần.

---

## Step 2: Xây dựng logic Tìm kiếm, Lọc khoảng thời gian & Chi tiết lịch trong `ScheduleService`

- [x] **2.1 Nâng cấp `ScheduleService.java`** (`src/main/java/com/gymmanagement/api/booking/service/ScheduleService.java`)
  - Cập nhật `weeklySchedule`, `dailySchedule` nhận thêm `keyword`, đồng thời bổ sung `rangeSchedule` và `getBookingDetail`:
  ```java
  package com.gymmanagement.api.booking.service;

  import com.gymmanagement.api.booking.dto.ScheduleDtos.DayColumn;
  import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleDetailResponse;
  import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleResponse;
  import com.gymmanagement.api.booking.dto.ScheduleDtos.SlotEntry;
  import com.gymmanagement.api.booking.dto.ScheduleDtos.TrainerRow;
  import com.gymmanagement.api.booking.entity.Booking;
  import com.gymmanagement.api.booking.entity.BookingStatus;
  import com.gymmanagement.api.booking.repository.BookingRepository;
  import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
  import java.text.Normalizer;
  import java.time.DayOfWeek;
  import java.time.Instant;
  import java.time.LocalDate;
  import java.time.LocalDateTime;
  import java.time.LocalTime;
  import java.time.ZoneId;
  import java.time.format.DateTimeFormatter;
  import java.time.format.TextStyle;
  import java.time.temporal.TemporalAdjusters;
  import java.util.ArrayList;
  import java.util.LinkedHashMap;
  import java.util.List;
  import java.util.Locale;
  import java.util.Map;
  import java.util.UUID;
  import org.springframework.stereotype.Service;
  import org.springframework.transaction.annotation.Transactional;

  @Service
  public class ScheduleService {

      private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
      private static final DateTimeFormatter DATE_FMT =
              DateTimeFormatter.ofPattern("dd/MM", Locale.forLanguageTag("vi-VN"));

      private final BookingRepository bookingRepository;

      public ScheduleService(BookingRepository bookingRepository) {
          this.bookingRepository = bookingRepository;
      }

      @Transactional(readOnly = true)
      public ScheduleResponse weeklySchedule(
              LocalDate anyDayInWeek, String keyword, String trainerId, String status) {
          LocalDate weekStart = anyDayInWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
          LocalDate weekEnd   = weekStart.plusDays(6);

          Instant from = weekStart.atStartOfDay(VIETNAM).toInstant();
          Instant to   = weekEnd.plusDays(1).atStartOfDay(VIETNAM).toInstant();

          List<Booking> bookings = filterBookings(
                  bookingRepository.findByScheduledStartAtBetweenOrderByScheduledStartAtAsc(from, to),
                  keyword, trainerId, status);

          LocalDate today = LocalDate.now(VIETNAM);
          List<LocalDate> days = weekStart.datesUntil(weekEnd.plusDays(1)).toList();

          List<DayColumn> columns = new ArrayList<>();
          for (LocalDate day : days) {
              Instant dayStart = day.atStartOfDay(VIETNAM).toInstant();
              Instant dayEnd   = day.plusDays(1).atStartOfDay(VIETNAM).toInstant();
              List<Booking> dayBookings = bookings.stream()
                      .filter(b -> !b.getScheduledStartAt().isBefore(dayStart)
                                && b.getScheduledStartAt().isBefore(dayEnd))
                      .toList();
              String dayLabel = day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("vi-VN"));
              columns.add(new DayColumn(
                      day, capitalize(dayLabel), DATE_FMT.format(day), day.equals(today), groupByTrainer(dayBookings)));
          }

          return buildResponse(weekStart, weekEnd, days, columns, bookings);
      }

      @Transactional(readOnly = true)
      public ScheduleResponse dailySchedule(
              LocalDate date, String keyword, String trainerId, String status) {
          Instant from = date.atStartOfDay(VIETNAM).toInstant();
          Instant to   = date.plusDays(1).atStartOfDay(VIETNAM).toInstant();

          List<Booking> bookings = filterBookings(
                  bookingRepository.findByScheduledStartAtBetweenOrderByScheduledStartAtAsc(from, to),
                  keyword, trainerId, status);

          LocalDate today = LocalDate.now(VIETNAM);
          String dayLabel = date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.forLanguageTag("vi-VN"));
          DayColumn col = new DayColumn(
                  date, capitalize(dayLabel), DATE_FMT.format(date), date.equals(today), groupByTrainer(bookings));

          return buildResponse(date, date, List.of(date), List.of(col), bookings);
      }

      /**
       * Filters PT schedule across an arbitrary date range [fromDate, toDate] (AD-04 Step 3).
       * Only generates DayColumns for dates that actually contain matching bookings.
       */
      @Transactional(readOnly = true)
      public ScheduleResponse rangeSchedule(
              LocalDate fromDate, LocalDate toDate, String keyword, String trainerId, String status) {
          if (fromDate == null && toDate == null) {
              return weeklySchedule(LocalDate.now(VIETNAM), keyword, trainerId, status);
          }
          if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
              throw new IllegalArgumentException("Ngày bắt đầu không được lớn hơn ngày kết thúc");
          }

          List<Booking> rawBookings;
          if (fromDate != null && toDate != null) {
              Instant from = fromDate.atStartOfDay(VIETNAM).toInstant();
              Instant to   = toDate.plusDays(1).atStartOfDay(VIETNAM).toInstant();
              rawBookings = bookingRepository.findByScheduledStartAtBetweenOrderByScheduledStartAtAsc(from, to);
          } else if (fromDate != null) {
              Instant from = fromDate.atStartOfDay(VIETNAM).toInstant();
              rawBookings = bookingRepository.findByScheduledStartAtGreaterThanEqualOrderByScheduledStartAtAsc(from);
          } else {
              Instant to = toDate.plusDays(1).atStartOfDay(VIETNAM).toInstant();
              rawBookings = bookingRepository.findByScheduledStartAtLessThanOrderByScheduledStartAtAsc(to);
          }

          List<Booking> bookings = filterBookings(rawBookings, keyword, trainerId, status);

          Map<LocalDate, List<Booking>> byDate = new LinkedHashMap<>();
          for (Booking b : bookings) {
              LocalDate d = b.getScheduledStartAt().atZone(VIETNAM).toLocalDate();
              byDate.computeIfAbsent(d, k -> new ArrayList<>()).add(b);
          }

          LocalDate today = LocalDate.now(VIETNAM);
          List<LocalDate> activeDays = new ArrayList<>(byDate.keySet());
          List<DayColumn> columns = activeDays.stream().map(day -> {
              String dayLabel = day.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.forLanguageTag("vi-VN"));
              return new DayColumn(
                      day, capitalize(dayLabel), DATE_FMT.format(day), day.equals(today),
                      groupByTrainer(byDate.get(day)));
          }).toList();

          LocalDate effectiveStart = fromDate != null ? fromDate
                  : (!activeDays.isEmpty() ? activeDays.get(0) : toDate);
          LocalDate effectiveEnd = toDate != null ? toDate
                  : (!activeDays.isEmpty() ? activeDays.get(activeDays.size() - 1) : fromDate);

          return buildResponse(effectiveStart, effectiveEnd, activeDays, columns, bookings);
      }

      /**
       * Returns full read-only details of a single PT booking (AD-04 section 3).
       */
      @Transactional(readOnly = true)
      public ScheduleDetailResponse getBookingDetail(UUID bookingId) {
          Booking b = bookingRepository.findWithDetailsById(bookingId)
                  .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch PT"));

          var member  = b.getMember();
          var trainer = b.getTrainer();
          var startZoned = b.getScheduledStartAt().atZone(VIETNAM);
          var endZoned   = b.getScheduledEndAt().atZone(VIETNAM);

          boolean isRejected = b.getStatus() == BookingStatus.REJECTED && b.getCancelledAt() == null;
          Instant cancelOrRejectInstant = b.getCancelledAt() != null ? b.getCancelledAt() : b.getRejectedAt();
          String cancelOrRejectReason   = (b.getCancelReason() != null && !b.getCancelReason().isBlank())
                  ? b.getCancelReason()
                  : b.getRejectionReason();

          return new ScheduleDetailResponse(
                  b.getId().toString(),
                  formatBookingCode(b.getId()),
                  member.getId().toString(),
                  member.getFullName(),
                  member.getMemberCode(),
                  member.getPhone(),
                  member.getAvatarUrl(),
                  trainer.getId().toString(),
                  trainer.getAccount().getDisplayName(),
                  trainer.getEmployeeCode(),
                  trainer.getAccount().getPhone(),
                  trainer.getAvatarUrl(),
                  startZoned.toLocalDate(),
                  startZoned.toLocalTime(),
                  endZoned.toLocalTime(),
                  b.getStatus().name(),
                  statusLabel(b.getStatus()),
                  statusCss(b.getStatus()),
                  toLocalDateTime(b.getCreatedAt()),
                  toLocalDateTime(b.getConfirmedAt()),
                  toLocalDateTime(cancelOrRejectInstant),
                  (cancelOrRejectReason != null && !cancelOrRejectReason.isBlank()) ? cancelOrRejectReason : null,
                  isRejected
          );
      }

      // ─── helpers ────────────────────────────────────────────────────────────

      private List<Booking> filterBookings(
              List<Booking> bookings, String keyword, String trainerId, String status) {
          String normalizedKeyword = normalizeForSearch(keyword);
          return bookings.stream()
                  .filter(b -> trainerId == null || trainerId.isBlank()
                          || b.getTrainer().getId().toString().equalsIgnoreCase(trainerId.trim()))
                  .filter(b -> status == null || status.isBlank()
                          || b.getStatus().name().equalsIgnoreCase(status.trim()))
                  .filter(b -> normalizedKeyword.isEmpty() || matchesTrainer(b, normalizedKeyword))
                  .toList();
      }

      private boolean matchesTrainer(Booking b, String normalizedKeyword) {
          String trainerName = normalizeForSearch(b.getTrainer().getAccount().getDisplayName());
          String trainerCode = normalizeForSearch(b.getTrainer().getEmployeeCode());
          return trainerName.contains(normalizedKeyword) || trainerCode.contains(normalizedKeyword);
      }

      private String normalizeForSearch(String input) {
          if (input == null || input.isBlank()) return "";
          String decomposed = Normalizer.normalize(input.trim(), Normalizer.Form.NFD);
          return decomposed.replaceAll("\\p{M}+", "")
                  .replace('đ', 'd')
                  .replace('Đ', 'D')
                  .toLowerCase(Locale.ROOT);
      }

      private List<TrainerRow> groupByTrainer(List<Booking> bookings) {
          Map<String, List<Booking>> byTrainer = new LinkedHashMap<>();
          for (Booking b : bookings) {
              byTrainer.computeIfAbsent(b.getTrainer().getId().toString(), k -> new ArrayList<>()).add(b);
          }
          return byTrainer.values().stream().map(group -> {
              var trainer = group.get(0).getTrainer();
              List<SlotEntry> slots = group.stream().map(b -> toSlot(b, VIETNAM)).toList();
              return new TrainerRow(
                      trainer.getId().toString(),
                      trainer.getAccount().getDisplayName(),
                      trainer.getAvatarUrl(),
                      slots);
          }).toList();
      }

      private ScheduleResponse buildResponse(
              LocalDate start, LocalDate end, List<LocalDate> days,
              List<DayColumn> columns, List<Booking> bookings) {
          int total     = bookings.size();
          int confirmed = (int) bookings.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED).count();
          int pending   = (int) bookings.stream().filter(b -> b.getStatus() == BookingStatus.PENDING).count();
          int completed = (int) bookings.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).count();
          return new ScheduleResponse(start, end, days, columns, total, confirmed, pending, completed);
      }

      private LocalDateTime toLocalDateTime(Instant instant) {
          return instant == null ? null : instant.atZone(VIETNAM).toLocalDateTime();
      }

      private String formatBookingCode(UUID id) {
          return "PTB-" + id.toString().substring(0, 8).toUpperCase(Locale.ROOT);
      }

      // ... giữ nguyên toSlot(...), statusLabel(...), statusCss(...), capitalize(...) hiện có
  }
  ```
  - **Guide:**
    - **Tìm kiếm thông minh không dấu (`normalizeForSearch`):** Cho phép Admin gõ `"nguyen van a"`, `"Nguyễn Văn A"`, `"pt-001"` hay `"PT-001"` đều khớp chính xác với tên hiển thị hoặc mã nhân viên của PT.
    - **Tối ưu gom nhóm ở `rangeSchedule`:** Nếu Admin lọc khoảng thời gian 3 tháng (`01/09` – `30/11`), thay vì sinh ra 91 cột ngày rỗng, hàm chỉ gom `DayColumn` cho những ngày thực sự có lịch đặt (`byDate`), giúp tải trang tức thì và giao diện gọn gàng.
    - **Tương thích ngược (nếu cần):** Nếu có chỗ khác gọi chữ ký cũ 3 tham số `weeklySchedule(date, trainerId, status)` / `dailySchedule(date, trainerId, status)`, có thể giữ thêm 2 overload mỏng gọi sang hàm 4 tham số với `keyword = null`.

---

## Step 3: Mở rộng & khóa phân quyền REST API trong `ScheduleController`

- [x] **3.1 Cập nhật `ScheduleController.java`** (`src/main/java/com/gymmanagement/api/booking/controller/ScheduleController.java`)
  - Khóa quyền `@PreAuthorize("hasRole('ADMIN')")` theo đúng đặc tả AD-04, bổ sung `keyword` cho `/weekly` & `/daily`, và thêm 2 endpoint mới `/range` cùng `/{bookingId}`:
  ```java
  package com.gymmanagement.api.booking.controller;

  import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleDetailResponse;
  import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleResponse;
  import com.gymmanagement.api.booking.service.ScheduleService;
  import io.swagger.v3.oas.annotations.Operation;
  import io.swagger.v3.oas.annotations.security.SecurityRequirement;
  import java.time.LocalDate;
  import java.util.UUID;
  import org.springframework.format.annotation.DateTimeFormat;
  import org.springframework.security.access.prepost.PreAuthorize;
  import org.springframework.web.bind.annotation.GetMapping;
  import org.springframework.web.bind.annotation.PathVariable;
  import org.springframework.web.bind.annotation.RequestMapping;
  import org.springframework.web.bind.annotation.RequestParam;
  import org.springframework.web.bind.annotation.RestController;

  @RestController
  @RequestMapping("/api/v1/schedule")
  @PreAuthorize("hasRole('ADMIN')")
  @SecurityRequirement(name = "bearerAuth")
  public class ScheduleController {

      private final ScheduleService scheduleService;

      public ScheduleController(ScheduleService scheduleService) {
          this.scheduleService = scheduleService;
      }

      @GetMapping("/weekly")
      @Operation(summary = "Lịch dạy PT toàn cơ sở theo tuần (Chỉ xem)")
      public ScheduleResponse weekly(
              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
              @RequestParam(required = false) String keyword,
              @RequestParam(required = false) String trainerId,
              @RequestParam(required = false) String status) {
          return scheduleService.weeklySchedule(
                  date != null ? date : LocalDate.now(), keyword, trainerId, status);
      }

      @GetMapping("/daily")
      @Operation(summary = "Lịch dạy PT toàn cơ sở theo ngày (Chỉ xem)")
      public ScheduleResponse daily(
              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
              @RequestParam(required = false) String keyword,
              @RequestParam(required = false) String trainerId,
              @RequestParam(required = false) String status) {
          return scheduleService.dailySchedule(
                  date != null ? date : LocalDate.now(), keyword, trainerId, status);
      }

      @GetMapping("/range")
      @Operation(summary = "Lọc lịch dạy PT theo khoảng thời gian (Chỉ xem)")
      public ScheduleResponse range(
              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
              @RequestParam(required = false) String keyword,
              @RequestParam(required = false) String trainerId,
              @RequestParam(required = false) String status) {
          return scheduleService.rangeSchedule(fromDate, toDate, keyword, trainerId, status);
      }

      @GetMapping("/{bookingId}")
      @Operation(summary = "Xem chi tiết một lịch PT (Chỉ xem - AD-04)")
      public ScheduleDetailResponse detail(@PathVariable String bookingId) {
          UUID id;
          try {
              id = UUID.fromString(bookingId);
          } catch (IllegalArgumentException ex) {
              throw new IllegalArgumentException("Mã lịch PT không hợp lệ");
          }
          return scheduleService.getBookingDetail(id);
      }
  }
  ```
  - **Guide:**
    - Nhận `@PathVariable String bookingId` rồi tự `UUID.fromString(...)` giúp khi URL truyền sai định dạng (VD: `/api/v1/schedule/invalid-id`), `GlobalExceptionHandler` bắt `IllegalArgumentException` và trả `400 BAD_REQUEST` kèm thông báo tiếng Việt `"Mã lịch PT không hợp lệ"` thay vì văng `MethodArgumentTypeMismatchException` thành lỗi `500`.
    - Các mapping tĩnh `/weekly`, `/daily`, `/range` luôn được Spring MVC ưu tiên khớp trước biến đường dẫn động `/{bookingId}`, nên không bao giờ xung đột.
    - Controller chỉ có duy nhất các `@GetMapping` — đảm bảo tuân thủ nghiêm ngặt mục **6. Quyền hạn và giới hạn** của AD-04.

---

## Step 4: Cập nhật `GymApiMemberClient` gọi API an toàn với tiếng Việt

- [x] **4.1 Bổ sung client methods & record `ScheduleDetailView` trong `GymApiMemberClient.java`** (`src/main/java/com/gymmanagement/api/admin/member/GymApiMemberClient.java`)
  - Cập nhật `weeklySchedule`, `dailySchedule` nhận thêm `keyword`, thêm `rangeSchedule`, `getScheduleDetail`, và khai báo record `ScheduleDetailView` ở cuối class:
  ```java
  // Thêm import ở đầu file:
  import java.net.URI;
  import java.time.LocalDateTime;

  // Thay thế weeklySchedule & dailySchedule cũ và bổ sung rangeSchedule + getScheduleDetail:
  public ScheduleView weeklySchedule(
          GymApiPrincipal principal, String date, String keyword, String trainerId, String status) {
      URI uri = UriComponentsBuilder.fromPath("/api/v1/schedule/weekly")
              .queryParamIfPresent("date", optional(date))
              .queryParamIfPresent("keyword", optional(keyword))
              .queryParamIfPresent("trainerId", optional(trainerId))
              .queryParamIfPresent("status", optional(status))
              .build()
              .encode()
              .toUri();
      return authorized(principal, token -> restClient.get()
              .uri(uri)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .body(ScheduleView.class));
  }

  public ScheduleView dailySchedule(
          GymApiPrincipal principal, String date, String keyword, String trainerId, String status) {
      URI uri = UriComponentsBuilder.fromPath("/api/v1/schedule/daily")
              .queryParamIfPresent("date", optional(date))
              .queryParamIfPresent("keyword", optional(keyword))
              .queryParamIfPresent("trainerId", optional(trainerId))
              .queryParamIfPresent("status", optional(status))
              .build()
              .encode()
              .toUri();
      return authorized(principal, token -> restClient.get()
              .uri(uri)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .body(ScheduleView.class));
  }

  public ScheduleView rangeSchedule(
          GymApiPrincipal principal, String fromDate, String toDate,
          String keyword, String trainerId, String status) {
      URI uri = UriComponentsBuilder.fromPath("/api/v1/schedule/range")
              .queryParamIfPresent("fromDate", optional(fromDate))
              .queryParamIfPresent("toDate", optional(toDate))
              .queryParamIfPresent("keyword", optional(keyword))
              .queryParamIfPresent("trainerId", optional(trainerId))
              .queryParamIfPresent("status", optional(status))
              .build()
              .encode()
              .toUri();
      return authorized(principal, token -> restClient.get()
              .uri(uri)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .body(ScheduleView.class));
  }

  public ScheduleDetailView getScheduleDetail(GymApiPrincipal principal, String bookingId) {
      return authorized(principal, token -> restClient.get()
              .uri("/api/v1/schedule/{bookingId}", bookingId)
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .body(ScheduleDetailView.class));
  }
  ```
  - Thêm record `ScheduleDetailView` ngay dưới `ScheduleView` trong cùng file `GymApiMemberClient.java`:
  ```java
  public record ScheduleDetailView(
          String bookingId,
          String bookingCode,
          String memberId,
          String memberName,
          String memberCode,
          String memberPhone,
          String memberAvatarUrl,
          String trainerId,
          String trainerName,
          String trainerCode,
          String trainerPhone,
          String trainerAvatarUrl,
          LocalDate trainingDate,
          LocalTime startTime,
          LocalTime endTime,
          String status,
          String statusLabel,
          String statusCss,
          LocalDateTime bookedAt,
          LocalDateTime confirmedAt,
          LocalDateTime cancelledAt,
          String cancelReason,
          boolean rejectedInsteadOfCancelled) {
  }
  ```
  - **Guide:**
    - **Lưu ý cực kỳ quan trọng về `URI`:** Khi `restClient` được cấu hình `baseUrl` (trong `GymApiClientConfig`), truyền `URI` tương đối (tạo từ `UriComponentsBuilder.fromPath(...).build().encode().toUri()`) sẽ được `DefaultUriBuilderFactory` ghép với `baseUrl` và **giữ nguyên chuỗi đã encode**, không bị encode lặp lần 2. Hãy kiểm tra nhanh `GymApiClientConfig.java`: nếu `restClient` cần chuỗi ghép `baseUrl`, hãy đảm bảo test thử với từ khóa có dấu như `"Nguyễn"`. *(Nếu `restClient.get().uri(URI)` báo thiếu host do `URI` tương đối không tự ghép `baseUrl` trong phiên bản Spring hiện tại, hãy dùng `restClient.get().uri(uriBuilder -> uriBuilder.path("/api/v1/schedule/weekly").queryParamIfPresent("date", optional(date))...build())` — cách dùng lambda `uriBuilder` của `RestClient` luôn ghép `baseUrl` VÀ encode UTF-8 chuẩn xác 100%!).*
    - **Khuyến nghị tốt nhất (an toàn tuyệt đối mọi phiên bản Spring Boot 3.x):** Dùng lambda `uriBuilder` trực tiếp của `RestClient`:
      ```java
      return authorized(principal, token -> restClient.get()
              .uri(uriBuilder -> uriBuilder
                      .path("/api/v1/schedule/weekly")
                      .queryParamIfPresent("date", optional(date))
                      .queryParamIfPresent("keyword", optional(keyword))
                      .queryParamIfPresent("trainerId", optional(trainerId))
                      .queryParamIfPresent("status", optional(status))
                      .build())
              .header(HttpHeaders.AUTHORIZATION, bearer(token))
              .retrieve()
              .body(ScheduleView.class));
      ```
      Áp dụng tương tự cho `dailySchedule` (`/api/v1/schedule/daily`) và `rangeSchedule` (`/api/v1/schedule/range`).

---

## Step 5: Nâng cấp `ScheduleManagementController` (Điều phối Lọc, Xem chi tiết & Quay lại)

- [x] **5.1 Cập nhật `ScheduleManagementController.java`** (`src/main/java/com/gymmanagement/api/admin/controller/ScheduleManagementController.java`)
  - Khóa route về `/admin/schedule` (tự động được `AdminSecurityConfig` bảo vệ `hasRole("ADMIN")`), xử lý đồng bộ các tham số tìm kiếm/lọc và thêm trang chi tiết `GET /admin/schedule/{bookingId}`:
  ```java
  package com.gymmanagement.api.admin.controller;

  import com.gymmanagement.api.admin.member.GymApiMemberClient;
  import com.gymmanagement.api.admin.member.GymApiMemberClient.ScheduleView;
  import com.gymmanagement.api.admin.member.MemberClientException;
  import com.gymmanagement.api.admin.security.GymApiPrincipal;
  import java.time.DayOfWeek;
  import java.time.LocalDate;
  import java.time.ZoneId;
  import java.time.format.DateTimeFormatter;
  import java.time.temporal.TemporalAdjusters;
  import org.springframework.format.annotation.DateTimeFormat;
  import org.springframework.security.access.prepost.PreAuthorize;
  import org.springframework.security.core.annotation.AuthenticationPrincipal;
  import org.springframework.stereotype.Controller;
  import org.springframework.ui.Model;
  import org.springframework.web.bind.annotation.GetMapping;
  import org.springframework.web.bind.annotation.PathVariable;
  import org.springframework.web.bind.annotation.RequestMapping;
  import org.springframework.web.bind.annotation.RequestParam;
  import org.springframework.web.util.UriComponentsBuilder;

  @Controller
  @RequestMapping("/admin/schedule")
  @PreAuthorize("hasRole('ADMIN')")
  public class ScheduleManagementController {

      private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
      private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;

      private final GymApiMemberClient client;

      public ScheduleManagementController(GymApiMemberClient client) {
          this.client = client;
      }

      @GetMapping
      public String schedule(
              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
              @RequestParam(defaultValue = "week") String view,
              @RequestParam(required = false) String keyword,
              @RequestParam(required = false) String trainerId,
              @RequestParam(required = false) String status,
              @AuthenticationPrincipal GymApiPrincipal principal,
              Model model) {

          LocalDate today = LocalDate.now(VIETNAM);
          LocalDate target = date != null ? date : today;
          boolean hasRangeFilter = fromDate != null || toDate != null;
          String effectiveView = hasRangeFilter ? "range"
                  : ("day".equalsIgnoreCase(view) ? "day" : "week");

          addAdminShell(model, principal);
          model.addAttribute("view", effectiveView);
          model.addAttribute("today", today);
          model.addAttribute("todayStr", ISO.format(today));
          model.addAttribute("currentDate", target);
          model.addAttribute("currentDateStr", ISO.format(target));
          model.addAttribute("fromDateStr", fromDate != null ? ISO.format(fromDate) : "");
          model.addAttribute("toDateStr", toDate != null ? ISO.format(toDate) : "");
          model.addAttribute("keyword", keyword != null ? keyword.trim() : "");
          model.addAttribute("selectedTrainerId", trainerId != null ? trainerId : "");
          model.addAttribute("selectedStatus", status != null ? status : "");

          // Navigation dates for Week / Day modes
          LocalDate weekStart = target.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
          model.addAttribute("prevWeek", ISO.format(weekStart.minusWeeks(1)));
          model.addAttribute("nextWeek", ISO.format(weekStart.plusWeeks(1)));
          model.addAttribute("prevDay",  ISO.format(target.minusDays(1)));
          model.addAttribute("nextDay",  ISO.format(target.plusDays(1)));

          // Build safe back URL so clicking "Quay lại danh sách lịch" preserves current filters
          model.addAttribute("currentScheduleUrl", buildCurrentUrl(
                  effectiveView, target, fromDate, toDate, keyword, trainerId, status));

          try {
              model.addAttribute("trainers", client.findTrainers(principal));
              ScheduleView schedule = switch (effectiveView) {
                  case "range" -> client.rangeSchedule(
                          principal,
                          fromDate != null ? ISO.format(fromDate) : null,
                          toDate != null ? ISO.format(toDate) : null,
                          keyword, trainerId, status);
                  case "day" -> client.dailySchedule(
                          principal, ISO.format(target), keyword, trainerId, status);
                  default -> client.weeklySchedule(
                          principal, ISO.format(target), keyword, trainerId, status);
              };
              model.addAttribute("schedule", schedule);
          } catch (MemberClientException e) {
              model.addAttribute("errorMessage", e.getMessage());
          }

          return "schedule/index";
      }

      @GetMapping("/{bookingId}")
      public String detail(
              @PathVariable String bookingId,
              @RequestParam(required = false) String back,
              @AuthenticationPrincipal GymApiPrincipal principal,
              Model model) {
          addAdminShell(model, principal);
          model.addAttribute("backUrl", sanitizeBackUrl(back));
          try {
              model.addAttribute("detail", client.getScheduleDetail(principal, bookingId));
          } catch (MemberClientException e) {
              model.addAttribute("errorMessage", e.getMessage());
          }
          return "schedule/detail";
      }

      private String buildCurrentUrl(
              String view, LocalDate date, LocalDate fromDate, LocalDate toDate,
              String keyword, String trainerId, String status) {
          var builder = UriComponentsBuilder.fromPath("/admin/schedule")
                  .queryParam("view", view);
          if ("range".equals(view)) {
              if (fromDate != null) builder.queryParam("fromDate", ISO.format(fromDate));
              if (toDate != null) builder.queryParam("toDate", ISO.format(toDate));
          } else if (date != null) {
              builder.queryParam("date", ISO.format(date));
          }
          if (keyword != null && !keyword.isBlank()) builder.queryParam("keyword", keyword.trim());
          if (trainerId != null && !trainerId.isBlank()) builder.queryParam("trainerId", trainerId.trim());
          if (status != null && !status.isBlank()) builder.queryParam("status", status.trim());
          return builder.build().toUriString();
      }

      private String sanitizeBackUrl(String back) {
          if (back != null && back.startsWith("/admin/schedule") && !back.startsWith("//")) {
              return back;
          }
          return "/admin/schedule";
      }

      private void addAdminShell(Model model, GymApiPrincipal principal) {
          model.addAttribute("portal", "admin");
          model.addAttribute("basePath", "/admin");
          model.addAttribute("isAdmin", true);
          model.addAttribute("roleName", "Quản trị viên");
          model.addAttribute("phone", principal.phone());
          model.addAttribute("fullName", principal.fullName());
      }
  }
  ```
  - **Guide:**
    - **Quy tắc chuyển chế độ tự nhiên:**
      - Khi Admin nhập `fromDate` hoặc `toDate` rồi bấm **Lọc lịch**, `hasRangeFilter = true` → tự động chuyển `effectiveView = "range"` để liệt kê toàn bộ lịch trong khoảng ngày đó.
      - Khi Admin không nhập `fromDate`/`toDate` mà chọn 1 ngày trên ô `Ngày tập (date)` → trang hiển thị đúng tuần chứa ngày đó (`view=week`) hoặc đúng ngày đó (`view=day`).
    - **Bảo mật tham số `back` (`sanitizeBackUrl`):** Chỉ cho phép redirect nội bộ về `/admin/schedule...`, chặn hoàn toàn nguy cơ kẻ xấu chèn URL ngoài (`?back=https://evil.com` hoặc `?back=//evil.com`).

---

## Step 6: Cập nhật giao diện Danh sách / Bảng lịch `templates/schedule/index.html`

- [x] **6.1 Chỉnh sửa `src/main/resources/templates/schedule/index.html`**
  - **Bước 6.1a – Bổ sung CSS cho ô input tìm kiếm / chọn ngày & thẻ lịch click được** (thêm vào thẻ `<style>` sẵn có trong `schedule/index.html`):
    ```css
    .schedule-filters .filter-group {
      display: flex; flex-direction: column; gap: 4px;
    }
    .schedule-filters .filter-group label {
      font-size: 11px; font-weight: 700; color: #6b7490; text-transform: uppercase; letter-spacing: .04em;
    }
    .schedule-filters input[type="text"],
    .schedule-filters input[type="date"] {
      height: 42px; padding: 0 12px; border: 1px solid var(--border);
      border-radius: 10px; background: #fff; color: #252b3c; font-size: 13px; font-weight: 600;
      outline: none;
    }
    .schedule-filters input[type="text"] { min-width: 230px; }
    .schedule-filters input:focus {
      border-color: var(--primary); box-shadow: 0 0 0 3px rgba(23,104,247,.1);
    }
    .schedule-filters .filter-actions {
      display: flex; align-items: flex-end; gap: 8px; align-self: flex-end;
    }
    a.booking-slot {
      display: block; text-decoration: none; color: inherit; cursor: pointer;
    }
    a.booking-slot:hover { background: #f3f7ff; }
    .range-day-badge {
      display: inline-flex; align-items: center; padding: 4px 10px; border-radius: 8px;
      background: #eef4ff; color: var(--primary); font-size: 12px; font-weight: 800;
    }
    ```

  - **Bước 6.1b – Chuẩn hóa tiêu đề Header (chế độ Chỉ xem theo AD-04):**
    ```html
    <header class="content-header">
      <div>
        <span class="eyebrow">Tra cứu lịch tập (Chỉ xem)</span>
        <h1>Xem lịch PT</h1>
        <p>Theo dõi các lịch tập đã đặt giữa Hội viên và PT trong hệ thống. Bấm vào từng lịch để xem chi tiết.</p>
      </div>
    </header>
    ```

  - **Bước 6.1c – Nâng cấp Form Tìm kiếm & Lọc lịch (hỗ trợ Tên/Mã PT, Ngày tập, Khoảng thời gian, đủ trạng thái):**
    ```html
    <form class="schedule-filters" method="get" th:action="@{/admin/schedule}">
      <input type="hidden" name="view" th:value="${view == 'range' ? 'week' : view}">

      <div class="filter-group">
        <label for="keywordInput">Tìm PT (Tên / Mã PT)</label>
        <input id="keywordInput" type="text" name="keyword" th:value="${keyword}"
               placeholder="VD: Nguyễn Văn A hoặc PT-...">
      </div>

      <div class="filter-group">
        <label for="trainerSelect">Huấn luyện viên</label>
        <select id="trainerSelect" name="trainerId">
          <option value="">-- Tất cả huấn luyện viên --</option>
          <option th:each="trainer : ${trainers}"
                  th:value="${trainer.id()}"
                  th:text="${trainer.fullName() + ' (' + trainer.employeeCode() + ')'}"
                  th:selected="${trainer.id() == selectedTrainerId}">
          </option>
        </select>
      </div>

      <div class="filter-group">
        <label for="statusSelect">Trạng thái</label>
        <select id="statusSelect" name="status">
          <option value="">-- Tất cả trạng thái --</option>
          <option value="CONFIRMED" th:selected="${selectedStatus == 'CONFIRMED'}">Đã xác nhận</option>
          <option value="PENDING" th:selected="${selectedStatus == 'PENDING'}">Chờ xác nhận</option>
          <option value="COMPLETED" th:selected="${selectedStatus == 'COMPLETED'}">Hoàn thành</option>
          <option value="CANCELLED_BY_MEMBER" th:selected="${selectedStatus == 'CANCELLED_BY_MEMBER'}">Hội viên hủy</option>
          <option value="CANCELLED_BY_TRAINER" th:selected="${selectedStatus == 'CANCELLED_BY_TRAINER'}">PT hủy</option>
          <option value="REJECTED" th:selected="${selectedStatus == 'REJECTED'}">Đã từ chối</option>
          <option value="EXPIRED" th:selected="${selectedStatus == 'EXPIRED'}">Đã hết hạn</option>
        </select>
      </div>

      <div class="filter-group">
        <label for="dateInput">Ngày tập</label>
        <input id="dateInput" type="date" name="date" th:value="${currentDateStr}">
      </div>

      <div class="filter-group">
        <label for="fromDateInput">Từ ngày</label>
        <input id="fromDateInput" type="date" name="fromDate" th:value="${fromDateStr}">
      </div>

      <div class="filter-group">
        <label for="toDateInput">Đến ngày</label>
        <input id="toDateInput" type="date" name="toDate" th:value="${toDateStr}">
      </div>

      <div class="filter-actions">
        <button type="submit" class="filter-btn">Lọc lịch</button>
        <a th:href="@{/admin/schedule(view=${view == 'range' ? 'week' : view})}" class="reset-btn">Đặt lại</a>
      </div>
    </form>
    ```

  - **Bước 6.1d – Cập nhật các link trên Toolbar (`Tuần trước`, `Tuần sau`, `Ngày trước`, `Ngày sau`, `Hôm nay`, `Xem Tuần`, `Xem Ngày`) & hiển thị khoảng ngày khi `view == 'range'`:**
    - Bổ sung `keyword=${keyword}` vào toàn bộ `th:href` của nút điều hướng tuần/ngày, `Hôm nay`, `Xem Tuần`, `Xem Ngày`, và đổi `@{/{portal}/schedule(portal=${portal}, ...)}` thành `@{/admin/schedule(...)}`.
    - Thêm nhãn hiển thị khoảng lọc khi `view == 'range'` bên trong `.schedule-toolbar`:
      ```html
      <div class="schedule-nav" th:if="${view == 'range'}">
        <span class="nav-period"
              th:text="${'Khoảng lọc: '
                + (!#strings.isEmpty(fromDateStr) ? fromDateStr : 'Từ đầu')
                + ' → '
                + (!#strings.isEmpty(toDateStr) ? toDateStr : 'Hiện tại')}">
        </span>
      </div>
      ```

  - **Bước 6.1e – Bọc liên kết Xem chi tiết vào các slot lịch (giữ nguyên 100% các field đang hiển thị):**
    - Ở **Weekly Grid View (`view == 'week'`)**: Đổi `<div class="booking-slot" th:each="slot : ${trainerRow.slots()}">` thành thẻ `<a>`:
      ```html
      <a class="booking-slot"
         th:each="slot : ${trainerRow.slots()}"
         th:href="@{/admin/schedule/{id}(id=${slot.bookingId()}, back=${currentScheduleUrl})}"
         title="Bấm để xem chi tiết lịch PT">
        <!-- GIỮ NGUYÊN toàn bộ nội dung slot-time, slot-member, slot-badge bên trong -->
      </a>
      ```
    - Ở **Daily / Range Table View**: Đổi điều kiện `<div th:if="${view == 'day' and schedule != null}">` thành `<div th:if="${(view == 'day' or view == 'range') and schedule != null}">`:
      - Nếu `view == 'range'` và `schedule.columns().isEmpty()`, hiển thị thông báo rỗng: `"Không có lịch PT nào phù hợp trong khoảng thời gian đã chọn."`
      - Trong tiêu đề `.table-summary` của từng nhóm PT, nếu `view == 'range'`, hiển thị thêm huy hiệu ngày của `col`:
        ```html
        <span class="range-day-badge" th:if="${view == 'range'}"
              th:text="${col.dayLabel() + ', ' + #temporals.format(col.date(), 'dd/MM/yyyy')}"></span>
        ```
      - Trong bảng `.daily-table`, thêm cột cuối `<th style="width: 110px;">Chi tiết</th>` và ở mỗi dòng `<tr>` thêm link xem chi tiết (hoặc gắn `clickable-row`):
        ```html
        <td>
          <a class="table-action"
             th:href="@{/admin/schedule/{id}(id=${slot.bookingId()}, back=${currentScheduleUrl})}">
            Xem chi tiết →
          </a>
        </td>
        ```

  - **Guide:**
    - Nhờ tái sử dụng khung bảng `.daily-table` cho cả `view == 'day'` và `view == 'range'`, giao diện giữ đúng các field mà bạn đã duyệt (*Khung giờ, Hội viên, Số điện thoại, Trạng thái*) đồng thời hiển thị rõ từng ngày khi lọc khoảng thời gian dài.
    - Khi Admin đang ở chế độ lọc khoảng thời gian (`view == 'range'`) mà bấm sang nút **Xem Tuần** hoặc **Xem Ngày**, link trên nút đó không truyền `fromDate`/`toDate` nên hệ thống tự thoát chế độ khoảng thời gian về lại chế độ Tuần/Ngày rất mượt.

---

## Step 7: Tạo mới trang Xem chi tiết lịch PT `templates/schedule/detail.html`

- [x] **7.1 Tạo file mới `src/main/resources/templates/schedule/detail.html`**
  - Sử dụng các class chuẩn có sẵn trong `static/css/app.css` (`.member-profile-card`, `.profile-heading`, `.profile-details`, `.status-badge`, `.back-link`) để hiển thị đủ **13 trường thông tin của AD-04** ở chế độ **Chỉ xem**:
  ```html
  <!doctype html>
  <html lang="vi" xmlns:th="http://www.thymeleaf.org">
  <head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title th:text="${detail != null ? 'Chi tiết lịch ' + detail.bookingCode() + ' - PulseFit' : 'Chi tiết lịch PT - PulseFit'}">
      Chi tiết lịch PT - PulseFit
    </title>
    <link rel="stylesheet" th:href="@{/css/app.css}">
  </head>
  <body class="app-page">
  <div class="app-shell">
    <aside th:replace="~{fragments/sidebar :: sidebar('schedule')}"></aside>
    <main class="app-main">

      <header class="content-header compact">
        <div>
          <a class="back-link" th:href="${backUrl}">← Quay lại danh sách lịch</a>
          <span class="eyebrow">Tra cứu lịch tập (Chỉ xem)</span>
          <h1>Chi tiết lịch PT</h1>
        </div>
      </header>

      <div th:if="${errorMessage}" class="alert alert--error" th:text="${errorMessage}"></div>

      <section class="member-profile-card" th:if="${detail != null}">
        <div class="profile-heading" style="justify-content: space-between; flex-wrap: wrap;">
          <div>
            <span class="eyebrow" style="margin-bottom: 4px;">Mã lịch PT</span>
            <h2 th:text="${detail.bookingCode()}">PTB-00000000</h2>
            <p style="margin-bottom: 0; font-size: 12px;" th:text="'ID hệ thống: ' + ${detail.bookingId()}">UUID</p>
          </div>
          <div class="profile-badges">
            <span class="status-badge"
                  th:classappend="' ' + ${detail.statusCss()}"
                  th:text="${detail.statusLabel()}">Trạng thái</span>
          </div>
        </div>

        <!-- 13 thông tin chuẩn theo Use Case AD-04 (Mục 3) -->
        <dl class="profile-details">
          <div>
            <dt>1. Mã lịch PT</dt>
            <dd th:text="${detail.bookingCode()}">PTB-00000000</dd>
          </div>
          <div>
            <dt>9. Trạng thái lịch</dt>
            <dd>
              <span class="status-badge"
                    th:classappend="' ' + ${detail.statusCss()}"
                    th:text="${detail.statusLabel()}">Trạng thái</span>
            </dd>
          </div>

          <div>
            <dt>2. Tên Member</dt>
            <dd th:text="${detail.memberName()}">Nguyễn Văn A</dd>
          </div>
          <div>
            <dt>3. Mã Member</dt>
            <dd th:text="${detail.memberCode()}">MEM-000000000000</dd>
          </div>

          <div>
            <dt>4. Tên PT</dt>
            <dd th:text="${detail.trainerName()}">Trần Văn B</dd>
          </div>
          <div>
            <dt>5. Mã PT</dt>
            <dd th:text="${detail.trainerCode()}">PT-00000000</dd>
          </div>

          <div>
            <dt>6. Ngày tập</dt>
            <dd th:text="${#temporals.format(detail.trainingDate(), 'dd/MM/yyyy')}">01/10/2026</dd>
          </div>
          <div>
            <dt>7 &amp; 8. Khung giờ tập (Bắt đầu – Kết thúc)</dt>
            <dd>
              <span>Bắt đầu: <strong th:text="${#temporals.format(detail.startTime(), 'HH:mm')}">08:00</strong></span>
              <span style="margin: 0 8px; color: var(--muted);">|</span>
              <span>Kết thúc: <strong th:text="${#temporals.format(detail.endTime(), 'HH:mm')}">09:00</strong></span>
            </dd>
          </div>

          <div>
            <dt>10. Thời điểm đặt lịch</dt>
            <dd th:text="${detail.bookedAt() != null ? #temporals.format(detail.bookedAt(), 'dd/MM/yyyy HH:mm') : '—'}">
              01/10/2026 07:30
            </dd>
          </div>
          <div>
            <dt>11. Thời điểm xác nhận</dt>
            <dd th:text="${detail.confirmedAt() != null ? #temporals.format(detail.confirmedAt(), 'dd/MM/yyyy HH:mm') : '—'}">
              —
            </dd>
          </div>

          <div>
            <dt th:text="${detail.rejectedInsteadOfCancelled() ? '12. Thời điểm hủy (PT từ chối)' : '12. Thời điểm hủy'}">
              12. Thời điểm hủy
            </dt>
            <dd th:text="${detail.cancelledAt() != null ? #temporals.format(detail.cancelledAt(), 'dd/MM/yyyy HH:mm') : '—'}">
              —
            </dd>
          </div>
          <div>
            <dt th:text="${detail.rejectedInsteadOfCancelled() ? '13. Lý do hủy (PT từ chối)' : '13. Lý do hủy'}">
              13. Lý do hủy
            </dt>
            <dd style="white-space: pre-wrap;"
                th:text="${detail.cancelReason() != null ? detail.cancelReason() : '—'}">—</dd>
          </div>
        </dl>

        <div class="package-detail-actions" style="border-top: 1px solid var(--border); padding-top: 20px;">
          <a class="secondary-button" th:href="${backUrl}">← Quay lại danh sách lịch</a>
        </div>
      </section>

    </main>
  </div>
  </body>
  </html>
  ```
  - **Guide:**
    - Nếu không muốn đánh số thứ tự `1.`, `2.`... trên nhãn `<dt>`, bạn có thể bỏ tiền tố số và giữ tên nhãn thuần (*Mã lịch PT, Tên Member, Mã Member, Tên PT, Mã PT, Ngày tập, Thời gian bắt đầu, Thời gian kết thúc, Trạng thái lịch, Thời điểm đặt lịch, Thời điểm xác nhận, Thời điểm hủy, Lý do hủy*). Nếu muốn tách riêng **Thời gian bắt đầu** và **Thời gian kết thúc** thành 2 ô `<div`> độc lập, chỉ cần tách `<dl>` thành 2 thẻ `<div><dt>Thời gian bắt đầu</dt><dd>...</dd></div>` và `<div><dt>Thời gian kết thúc</dt><dd>...</dd></div>`.
    - Tuyệt đối không đặt bất kỳ `<form method="post">` hay nút thao tác nào trên trang này để đảm bảo đúng giới hạn quyền của Admin (AD-04 Mục 6).

---

## Step 8: Viết Automated Tests kiểm chứng nghiệp vụ & phân quyền

- [x] **8.1 Tạo file test `ScheduleManagementTest.java`** (`src/test/java/com/gymmanagement/api/admin/controller/ScheduleManagementTest.java`)
  - Bao phủ cả tầng Service/API lẫn Web Portal (tham khảo cấu trúc `@WebMvcTest` của `ReceptionistPortalTest.java`):
  ```java
  package com.gymmanagement.api.admin.controller;

  import com.gymmanagement.api.admin.member.GymApiMemberClient;
  import com.gymmanagement.api.admin.member.GymApiMemberClient.ScheduleDetailView;
  import com.gymmanagement.api.admin.member.GymApiMemberClient.ScheduleView;
  import com.gymmanagement.api.admin.security.*;
  import com.gymmanagement.api.auth.entity.AppUser;
  import com.gymmanagement.api.auth.entity.UserRole;
  import com.gymmanagement.api.auth.repository.AppUserRepository;
  import com.gymmanagement.api.booking.controller.ScheduleController;
  import com.gymmanagement.api.booking.service.ScheduleService;
  import com.gymmanagement.api.shared.security.JwtService;
  import com.gymmanagement.api.shared.security.SecurityConfig;
  import java.time.LocalDate;
  import java.time.LocalDateTime;
  import java.time.LocalTime;
  import java.util.List;
  import java.util.Optional;
  import java.util.UUID;
  import org.junit.jupiter.api.Test;
  import org.springframework.beans.factory.annotation.Autowired;
  import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
  import org.springframework.context.annotation.ComponentScan;
  import org.springframework.context.annotation.FilterType;
  import org.springframework.context.annotation.Import;
  import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
  import org.springframework.security.core.authority.SimpleGrantedAuthority;
  import org.springframework.test.context.bean.override.mockito.MockitoBean;
  import org.springframework.test.web.servlet.MockMvc;

  import static org.assertj.core.api.Assertions.assertThat;
  import static org.mockito.ArgumentMatchers.any;
  import static org.mockito.ArgumentMatchers.eq;
  import static org.mockito.Mockito.verify;
  import static org.mockito.Mockito.when;
  import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
  import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
  import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
  import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
  import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
  import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
  import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
  import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

  @WebMvcTest(
          controllers = {ScheduleManagementController.class, ScheduleController.class},
          excludeFilters = @ComponentScan.Filter(
                  type = FilterType.ASSIGNABLE_TYPE,
                  classes = com.gymmanagement.api.admin.member.MemberWebConfig.class))
  @Import({SecurityConfig.class, AdminSecurityConfig.class, PortalAccountGuard.class})
  class ScheduleManagementTest {

      @Autowired MockMvc mvc;
      @MockitoBean GymApiMemberClient client;
      @MockitoBean ScheduleService scheduleService;
      @MockitoBean AppUserRepository accounts;
      @MockitoBean JwtService jwt;
      @MockitoBean GymApiAuthenticationProvider provider;
      @MockitoBean AdminTokenRevocationHandler logout;

      private final UUID accountId = UUID.randomUUID();
      private final UUID bookingId = UUID.fromString("a1b2c3d4-1111-2222-3333-444455556666");

      @Test
      void adminCanFilterScheduleByKeywordAndDateRange() throws Exception {
          var auth = portal("ADMIN");
          when(client.findTrainers(any())).thenReturn(List.of());
          when(client.rangeSchedule(any(), eq("2026-11-01"), eq("2026-11-30"), eq("PT-001"), any(), any()))
                  .thenReturn(new ScheduleView(
                          LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                          List.of(), List.of(), 0, 0, 0, 0));

          mvc.perform(get("/admin/schedule")
                          .with(authentication(auth))
                          .param("fromDate", "2026-11-01")
                          .param("toDate", "2026-11-30")
                          .param("keyword", "PT-001"))
                  .andExpect(status().isOk())
                  .andExpect(view().name("schedule/index"));

          verify(client).rangeSchedule(any(), eq("2026-11-01"), eq("2026-11-30"), eq("PT-001"), any(), any());
      }

      @Test
      void adminCanViewAll13DetailFieldsAndReturnToList() throws Exception {
          var auth = portal("ADMIN");
          when(client.getScheduleDetail(any(), eq(bookingId.toString()))).thenReturn(new ScheduleDetailView(
                  bookingId.toString(), "PTB-A1B2C3D4",
                  UUID.randomUUID().toString(), "Lê Hội Viên", "MEM-123456789ABC", "0909000111", null,
                  UUID.randomUUID().toString(), "Trần Huấn Luyện", "PT-88889999", "0909000222", null,
                  LocalDate.of(2026, 11, 28), LocalTime.of(8, 0), LocalTime.of(9, 0),
                  "CANCELLED_BY_MEMBER", "HV hủy", "status-inactive",
                  LocalDateTime.of(2026, 11, 25, 10, 15),
                  LocalDateTime.of(2026, 11, 25, 11, 0),
                  LocalDateTime.of(2026, 11, 27, 19, 30),
                  "Bận công tác đột xuất", false));

          String html = mvc.perform(get("/admin/schedule/" + bookingId)
                          .with(authentication(auth))
                          .param("back", "/admin/schedule?view=week&keyword=PT-8888"))
                  .andExpect(status().isOk())
                  .andExpect(view().name("schedule/detail"))
                  .andReturn().getResponse().getContentAsString();

          assertThat(html).contains(
                  "PTB-A1B2C3D4",
                  "Lê Hội Viên", "MEM-123456789ABC",
                  "Trần Huấn Luyện", "PT-88889999",
                  "28/11/2026", "08:00", "09:00",
                  "HV hủy",
                  "25/11/2026 10:15", "25/11/2026 11:00", "27/11/2026 19:30",
                  "Bận công tác đột xuất",
                  "/admin/schedule?view=week&amp;keyword=PT-8888");
      }

      @Test
      void nonAdminRolesAreBlockedAndNoMutationAllowed() throws Exception {
          mvc.perform(get("/admin/schedule").with(authentication(portal("RECEPTIONIST"))))
                  .andExpect(redirectedUrl("/access-denied"));

          mvc.perform(get("/api/v1/schedule/weekly").with(user(accountId.toString()).roles("RECEPTIONIST")))
                  .andExpect(status().isForbidden());

          mvc.perform(get("/api/v1/schedule/" + bookingId).with(user(accountId.toString()).roles("MEMBER")))
                  .andExpect(status().isForbidden());

          // Admin không được POST / DELETE lịch
          mvc.perform(post("/api/v1/schedule").with(user(accountId.toString()).roles("ADMIN")))
                  .andExpect(status().is4xxClientError());
          mvc.perform(delete("/api/v1/schedule/" + bookingId).with(user(accountId.toString()).roles("ADMIN")))
                  .andExpect(status().is4xxClientError());
      }

      private UsernamePasswordAuthenticationToken portal(String role) {
          var principal = new GymApiPrincipal(
                  accountId.toString(), "Admin Test", "0900000001", "admin@pulsefit.vn", role, "token", "refresh");
          var account = new AppUser("0900000001", "admin@pulsefit.vn", "hash", UserRole.valueOf(role), false);
          when(accounts.findById(accountId)).thenReturn(Optional.of(account));
          return new UsernamePasswordAuthenticationToken(
                  principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
      }
  }
  ```

- [x] **8.2 Chạy kiểm tra biên dịch & chạy bộ test mới**
  ```powershell
  .\mvnw.cmd -f backend/gym-api/pom.xml test -Dtest=ScheduleManagementTest
  ```
  - **Guide:** Đảm bảo cả 3 test case đều Xanh (`BUILD SUCCESS`) trước khi kiểm thử trên trình duyệt.

---

## Step 9: Kiểm thử thủ công End-to-End theo đúng 4 bước của AD-04

- [ ] **9.1 Bước 1 & Bước 2 – Truy cập & Xem danh sách lịch**
  1. Đăng nhập cổng quản trị bằng tài khoản **Admin** → chọn menu **Lịch PT** (`/admin/schedule`).
  2. Kiểm tra chế độ **Xem Tuần** và **Xem Ngày**: các trường hiển thị gọn như cũ (Khung giờ, Hội viên, SĐT, PT, Trạng thái), không bị vỡ bố cục.

- [ ] **9.2 Bước 3 – Tìm kiếm & Lọc lịch**
  1. **Tìm theo Mã PT:** Nhập mã PT (VD: `PT-...`) vào ô *Tìm PT* → bấm **Lọc lịch** → chỉ hiển thị lịch của PT có mã khớp.
  2. **Tìm theo Tên PT (có dấu & không dấu):** Nhập tên PT không dấu (VD: `nguyen`) → bấm **Lọc lịch** → khớp đúng PT tên `Nguyễn...`.
  3. **Lọc theo Ngày tập:** Chuyển sang **Xem Ngày**, chọn 1 ngày cụ thể trên ô *Ngày tập* → bấm **Lọc lịch** → hiển thị đúng lịch ngày đó.
  4. **Lọc theo Khoảng thời gian:** Nhập *Từ ngày* `01/11/2026` và *Đến ngày* `30/11/2026` → bấm **Lọc lịch** → chuyển sang bảng danh sách theo khoảng thời gian, hiển thị đúng các ngày có lịch trong tháng 11.
  5. **Kiểm tra dữ liệu không hợp lệ:** Nhập *Từ ngày* lớn hơn *Đến ngày* → bấm **Lọc lịch** → hiện thông báo lỗi màu đỏ *"Ngày bắt đầu không được lớn hơn ngày kết thúc"*, không bị lỗi trang trắng `500`.

- [ ] **9.3 Mục 3 & Bước 4 – Xem chi tiết 1 lịch PT & Quay lại danh sách**
  1. Từ kết quả vừa lọc, bấm vào 1 thẻ lịch (ở chế độ Tuần) hoặc nút **Xem chi tiết →** (ở chế độ Ngày / Khoảng thời gian).
  2. Kiểm tra trang `/admin/schedule/{bookingId}` hiển thị đủ **13 thông tin**:
     - Mã lịch PT (`PTB-...`), Tên Member, Mã Member (`MEM-...`), Tên PT, Mã PT (`PT-...`), Ngày tập, Thời gian bắt đầu, Thời gian kết thúc, Trạng thái lịch, Thời điểm đặt lịch, Thời điểm xác nhận (nếu đã xác nhận), Thời điểm hủy & Lý do hủy (thử với 1 lịch đã hủy/từ chối và 1 lịch đang chờ xác nhận).
  3. Kiểm tra trang chi tiết **không có bất kỳ nút tạo/sửa/xác nhận/hủy/xóa lịch nào**.
  4. Bấm **`← Quay lại danh sách lịch`** → quay lại đúng màn hình danh sách kèm nguyên vẹn các điều kiện lọc trước đó.
