# Checklist Fix Bug: Duyệt bảo lưu chuyển `ON_HOLD` sai thời điểm

## 0. Mô tả lỗi và mục tiêu

**Lỗi hiện tại**

| Thời điểm | Hành vi hiện tại (SAI) | Hành vi mong muốn (ĐÚNG) |
|---|---|---|
| Admin bấm "Phê duyệt" (VD: 26/11) cho đơn 01/12 → 01/06 | `HoldRequest.approve()` → `MemberSubscription.applyApprovedHold()` đổi ngay `status = ON_HOLD` | Chỉ cộng `holdDays` vào `endDate`, `frozenDaysTotal`. Gói vẫn `ACTIVE` cho tới hết ngày 30/11 |
| 26/11 → 30/11 | Member bị chặn QR / Check-in ("Gói tập đang được bảo lưu") | Member vẫn tập bình thường |
| 00:00 ngày 01/12 | Scheduler không làm gì (gói đã `ON_HOLD` sẵn) | Scheduler chuyển `ACTIVE → ON_HOLD` + gửi thông báo "Bắt đầu bảo lưu" |
| 00:00 ngày 02/06 | Scheduler chuyển `ON_HOLD → ACTIVE` | Giữ nguyên (đã đúng) |

**Nguyên tắc sửa**

1. Thời điểm duyệt **chỉ** ghi nhận đơn + gia hạn `endDate` (giữ cách tính hiện tại để `endHoldEarly()` vẫn trừ lại đúng).
2. Trạng thái `ON_HOLD` **chỉ** được bật khi `requestedStartDate <= today <= requestedEndDate`.
   - Nếu duyệt đúng vào ngày bắt đầu (hoặc duyệt trễ khi đã qua ngày bắt đầu) → bật `ON_HOLD` ngay.
   - Nếu ngày bắt đầu ở tương lai → để Scheduler bật lúc 00:00 của `requestedStartDate`.
3. Scheduler phải kiểm tra **cả** `requestedStartDate` và `requestedEndDate`.
4. Chức năng "Kết thúc bảo lưu sớm" phải xử lý được trường hợp đơn đã duyệt nhưng **chưa bắt đầu** (gói vẫn `ACTIVE`).
5. Sửa lại dữ liệu cũ đã bị chuyển `ON_HOLD` sai.

**Các file liên quan**

- `src/main/java/com/gymmanagement/api/membership/entity/MemberSubscription.java`
- `src/main/java/com/gymmanagement/api/membership/entity/HoldRequest.java`
- `src/main/java/com/gymmanagement/api/membership/service/AdminHoldRequestService.java`
- `src/main/java/com/gymmanagement/api/membership/service/MemberHoldRequestService.java`
- `src/main/java/com/gymmanagement/api/membership/scheduler/HoldRequestScheduler.java`
- (mới) `src/test/java/com/gymmanagement/api/membership/HoldRequestLifecycleTest.java`

> Quy ước: `today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))`. Nên truyền `today` vào method của entity (thay vì gọi `LocalDate.now()` bên trong) để dễ viết unit test.

---

## Step 1: Tách "gia hạn gói" và "bật trạng thái bảo lưu" trong `MemberSubscription`

- [x] **1.1 Đổi `applyApprovedHold()` để KHÔNG tự set `ON_HOLD` vô điều kiện**
  - **Hướng dẫn:** Thêm tham số `today`. Vẫn cộng `holdDays` vào `endDate`/`frozenDaysTotal`, nhưng chỉ đổi trạng thái khi khoảng bảo lưu đã bắt đầu và gói đang `ACTIVE`.
  ```java
  public void applyApprovedHold(LocalDate requestedStartDate,
                                LocalDate requestedEndDate,
                                LocalDate today) {
      long holdDays = java.time.temporal.ChronoUnit.DAYS.between(
              requestedStartDate, requestedEndDate) + 1;
      this.endDate = this.endDate.plusDays(holdDays);
      this.frozenDaysTotal = Math.addExact(this.frozenDaysTotal, Math.toIntExact(holdDays));

      boolean holdStarted = !today.isBefore(requestedStartDate)
              && !today.isAfter(requestedEndDate);
      if (holdStarted) {
          beginApprovedHold();      // chỉ đổi khi đang ACTIVE
      }
      // Ngược lại: giữ nguyên ACTIVE, Scheduler sẽ bật ON_HOLD vào requestedStartDate
  }
  ```
- [x] **1.2 Giữ nguyên `beginApprovedHold()` và `finishApprovedHold()`** (đã có guard theo trạng thái, không cần sửa).
- [x] **1.3 Thêm method hủy bảo lưu chưa bắt đầu `cancelUpcomingHold(long holdDays)`**
  - **Hướng dẫn:** Dùng cho trường hợp Admin/Lễ tân "kết thúc bảo lưu sớm" khi đơn đã duyệt nhưng chưa tới ngày bắt đầu (gói đang `ACTIVE`). Trừ lại toàn bộ số ngày đã cộng lúc duyệt, giữ `ACTIVE`.
  ```java
  public void cancelUpcomingHold(long holdDays) {
      if (status != SubscriptionStatus.ACTIVE) {
          throw new IllegalStateException("Gói tập không ở trạng thái hoạt động");
      }
      if (holdDays <= 0 || holdDays > frozenDaysTotal) {
          throw new IllegalArgumentException("Số ngày hủy bảo lưu không hợp lệ");
      }
      endDate = endDate.minusDays(holdDays);
      frozenDaysTotal = Math.subtractExact(frozenDaysTotal, Math.toIntExact(holdDays));
  }
  ```
- [x] **1.4 Kiểm tra:** `mvn -q compile` — sẽ báo lỗi ở `HoldRequest.approve()` vì đổi chữ ký, sửa ở Step 2.

---

## Step 2: Sửa `HoldRequest.approve()` và `HoldRequest.endEarly()`

- [x] **2.1 Thêm tham số `today` cho `approve()` + chặn duyệt đơn đã quá hạn**
  - **Hướng dẫn:** Nếu `today` đã sau `requestedEndDate` thì đơn không còn ý nghĩa → không cho duyệt.
  ```java
  public void approve(Admin admin, String note, Instant instant, LocalDate today) {
      if (status != HoldRequestStatus.PENDING) {
          throw new IllegalStateException("Chỉ có thể duyệt yêu cầu đang chờ xử lý");
      }
      if (today.isAfter(requestedEndDate)) {
          throw new IllegalStateException("Đơn bảo lưu đã quá thời hạn, không thể duyệt");
      }
      processedBy = admin;
      adminNote = note;
      processedAt = instant;
      status = HoldRequestStatus.APPROVED;
      subscription.applyApprovedHold(requestedStartDate, requestedEndDate, today);
  }
  ```
- [x] **2.2 Thêm helper xác định đơn đã bắt đầu / đang hiệu lực** (dùng lại ở Scheduler & Service)
  ```java
  public boolean isActiveOn(LocalDate date) {
      return status == HoldRequestStatus.APPROVED
              && endedEarlyAt == null
              && !date.isBefore(requestedStartDate)
              && !date.isAfter(requestedEndDate);
  }

  public boolean isUpcomingOn(LocalDate date) {
      return status == HoldRequestStatus.APPROVED
              && endedEarlyAt == null
              && date.isBefore(requestedStartDate);
  }

  public boolean isFinishedOn(LocalDate date) {
      return endedEarlyAt != null || date.isAfter(requestedEndDate);
  }
  ```
- [x] **2.3 Sửa `endEarly()` để xử lý trường hợp chưa bắt đầu bảo lưu**
  - **Hướng dẫn:** Nếu `resumeDate < requestedStartDate` → gói vẫn `ACTIVE`, gọi `cancelUpcomingHold(toàn bộ holdDays)`. Ngược lại giữ logic cũ (`finishApprovedHoldEarly`).
  ```java
  public void endEarly(LocalDate resumeDate, Instant instant) {
      if (status != HoldRequestStatus.APPROVED || endedEarlyAt != null) {
          throw new IllegalStateException("Yêu cầu bảo lưu không thể kết thúc sớm");
      }
      if (resumeDate.isAfter(requestedEndDate)) {
          throw new IllegalStateException("Thời gian bảo lưu đã kết thúc");
      }
      if (resumeDate.isBefore(requestedStartDate)) {
          long totalDays = java.time.temporal.ChronoUnit.DAYS.between(
                  requestedStartDate, requestedEndDate) + 1;
          subscription.cancelUpcomingHold(totalDays);
          actualEndDate = null; // chưa từng bảo lưu ngày nào
          endedEarlyAt = instant;
          adminNote = "Đã hủy bảo lưu trước ngày bắt đầu (" + resumeDate + ")";
          return;
      }
      long unusedDays = java.time.temporal.ChronoUnit.DAYS.between(
              resumeDate, requestedEndDate) + 1;
      subscription.finishApprovedHoldEarly(unusedDays);
      actualEndDate = resumeDate.minusDays(1);
      endedEarlyAt = instant;
      adminNote = "Đã kết thúc bảo lưu sớm ngày " + resumeDate;
  }
  ```

---

## Step 3: Sửa `AdminHoldRequestService.approveRequest()`

- [x] **3.1 Truyền `today` vào `approve()`**
  ```java
  LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
  request.approve(admin, "Đã duyệt trên cổng quản trị", Instant.now(), today);
  request.getSubscription().getMember().setMembershipEndDate(
          request.getSubscription().getEndDate());
  ```
- [x] **3.2 Sửa nội dung thông báo cho Member** để rõ ngày bắt đầu hiệu lực:
  ```java
  boolean startsNow = !today.isBefore(request.getRequestedStartDate());
  String message = startsNow
          ? String.format("Yêu cầu bảo lưu từ %s đến %s đã được duyệt. Gói tập của bạn đã chuyển sang trạng thái bảo lưu.",
                  request.getRequestedStartDate(), request.getRequestedEndDate())
          : String.format("Yêu cầu bảo lưu từ %s đến %s đã được duyệt. Gói tập vẫn hoạt động bình thường đến hết ngày %s.",
                  request.getRequestedStartDate(), request.getRequestedEndDate(),
                  request.getRequestedStartDate().minusDays(1));
  ```
- [x] **3.3 Sửa lỗi encoding** các chuỗi tiếng Việt trong file đang bị lỗi (`KhÃ´ng tÃ¬m tháº¥y...`). Mở file bằng UTF-8, gõ lại chuỗi đúng: "Không tìm thấy yêu cầu bảo lưu", "Phê duyệt bảo lưu", "Từ chối bảo lưu", "Yêu cầu bảo lưu bị từ chối. Lý do: ".
- [x] **3.4 Tìm các chỗ khác gọi `approve(` / `applyApprovedHold(`** và cập nhật chữ ký:
  ```powershell
  Get-ChildItem -Recurse src -Filter *.java | Select-String "\.approve\(|applyApprovedHold\("
  ```

---

## Step 4: Sửa `HoldRequestScheduler.updateHoldStatuses()`

- [x] **4.1 Thay toàn bộ vòng lặp xử lý đơn APPROVED** bằng logic dựa trên helper ở Step 2.2:
  ```java
  for (List<HoldRequest> requests : requestsBySubscription.values()) {
      var subscription = requests.get(0).getSubscription();

      boolean holdActiveToday = requests.stream().anyMatch(req -> req.isActiveOn(today));
      boolean allFinished    = requests.stream().allMatch(req -> req.isFinishedOn(today));

      if (holdActiveToday && subscription.getStatus() == SubscriptionStatus.ACTIVE) {
          // Tới ngày requestedStartDate -> bật bảo lưu
          subscription.beginApprovedHold();
          memberSubscriptionRepository.save(subscription);
          notificationService.sendSystemNotification(
                  subscription.getMember().getAccount(),
                  "Bắt đầu bảo lưu",
                  "Gói tập của bạn đã chuyển sang trạng thái bảo lưu.");
      } else if (!holdActiveToday && subscription.getStatus() == SubscriptionStatus.ON_HOLD) {
          // Hết bảo lưu (allFinished) HOẶC dữ liệu cũ bị ON_HOLD sớm (đơn chưa tới ngày bắt đầu)
          subscription.finishApprovedHold();
          memberSubscriptionRepository.save(subscription);
          if (allFinished) {
              notificationService.sendSystemNotification(
                      subscription.getMember().getAccount(),
                      "Kết thúc bảo lưu",
                      "Thời gian bảo lưu đã kết thúc. Gói tập của bạn đã hoạt động trở lại.");
          }
      }
  }
  ```
  - **Giải thích:**
    - Điều kiện bật `ON_HOLD` giờ có `!today.isBefore(requestedStartDate)` (nằm trong `isActiveOn`).
    - Nhánh `else if` dùng `!holdActiveToday` thay vì `allFinished` để **tự sửa dữ liệu cũ**: gói đang `ON_HOLD` nhưng hôm nay không thuộc khoảng bảo lưu nào (đơn chưa bắt đầu) → trả về `ACTIVE`, không gửi thông báo "Kết thúc bảo lưu".
- [x] **4.2 Giữ nguyên thứ tự xử lý đầu hàm** (EXPIRED trước, SCHEDULED → ACTIVE sau, rồi mới xử lý bảo lưu). Vì `endDate` đã được cộng `holdDays` lúc duyệt nên gói có đơn sắp bảo lưu sẽ không bị chuyển nhầm sang `EXPIRED`.
- [x] **4.3 Giữ `@EventListener(ApplicationReadyEvent.class)`** để khi restart server, dữ liệu sai sẽ được sửa ngay (không phải đợi tới 00:00).

---

## Step 5: Sửa `MemberHoldRequestService.endHoldEarly()`

- [x] **5.1 Không cần đổi bộ lọc** (đã lọc `APPROVED`, chưa kết thúc sớm, `!today.isAfter(requestedEndDate)` → bao gồm cả đơn chưa bắt đầu). Logic phân nhánh đã nằm trong `HoldRequest.endEarly()` (Step 2.3).
- [x] **5.2 Kiểm tra lại thông báo lỗi** khi Lễ tân bấm nút trên UI: với gói `ACTIVE` có đơn sắp bảo lưu, thao tác giờ là "Hủy bảo lưu sắp tới". Nếu UI (web admin / app lễ tân) đang chỉ hiển thị nút khi `status == ON_HOLD`, cân nhắc hiển thị thêm khi có đơn `APPROVED` sắp diễn ra (tùy chọn).
- [x] **5.3 Kiểm tra `submitHoldRequest()`**: điều kiện `hasOpenRequest` đã chặn gửi đơn mới khi có đơn `APPROVED` chưa kết thúc (kể cả chưa bắt đầu) → giữ nguyên.

---

## Step 6: Sửa dữ liệu cũ bị `ON_HOLD` sai

- [ ] **6.1 Cách 1 (khuyến nghị):** Restart backend. Scheduler chạy ở `ApplicationReadyEvent` với nhánh 4.1 sẽ tự đưa các gói `ON_HOLD` mà đơn chưa tới ngày bắt đầu về `ACTIVE`.
- [ ] **6.2 Cách 2 (thủ công, nếu cần):** chạy SQL kiểm tra trước, rồi update:
  ```sql
  -- Kiểm tra các gói bị ON_HOLD sớm
  SELECT s.id, s.status, h.requested_start_date, h.requested_end_date
  FROM member_subscriptions s
  JOIN hold_requests h ON h.subscription_id = s.id
  WHERE s.status = 'ON_HOLD'
    AND h.status = 'APPROVED'
    AND h.ended_early_at IS NULL
    AND h.requested_start_date > CURRENT_DATE;

  -- Sửa
  UPDATE member_subscriptions s
  SET status = 'ACTIVE'
  WHERE s.status = 'ON_HOLD'
    AND EXISTS (SELECT 1 FROM hold_requests h
                WHERE h.subscription_id = s.id
                  AND h.status = 'APPROVED'
                  AND h.ended_early_at IS NULL
                  AND h.requested_start_date > CURRENT_DATE)
    AND NOT EXISTS (SELECT 1 FROM hold_requests h
                    WHERE h.subscription_id = s.id
                      AND h.status = 'APPROVED'
                      AND h.ended_early_at IS NULL
                      AND CURRENT_DATE BETWEEN h.requested_start_date AND h.requested_end_date);
  ```
  - **Lưu ý:** Không sửa `end_date` / `frozen_days_total` vì vẫn giữ quy ước cộng ngày ngay lúc duyệt.

---

## Step 7: Viết Unit test `HoldRequestLifecycleTest`

- [x] **7.1 Tạo file** `src/test/java/com/gymmanagement/api/membership/HoldRequestLifecycleTest.java` (JUnit 5, không cần Spring context — test trực tiếp entity). Tạo `MemberSubscription` qua constructor.
- [x] **7.2 Các test case bắt buộc:**

  | # | Kịch bản | Kỳ vọng |
  |---|---|---|
  | 1 | Duyệt ngày 26/11, đơn 01/12 → 01/06 | `status == ACTIVE`, `endDate` cộng đủ `holdDays`, `frozenDaysTotal == holdDays` |
  | 2 | Duyệt ngày 01/12 (đúng ngày bắt đầu) | `status == ON_HOLD` |
  | 3 | Duyệt trễ ngày 05/12 (đã qua ngày bắt đầu) | `status == ON_HOLD` |
  | 4 | Duyệt ngày 02/06 (đã qua ngày kết thúc) | Ném `IllegalStateException` |
  | 5 | `isActiveOn(30/11)` = false, `isActiveOn(01/12)` = true, `isActiveOn(01/06)` = true, `isActiveOn(02/06)` = false | Đúng như trên |
  | 6 | Duyệt 26/11, `endEarly(28/11)` (chưa bắt đầu) | `status == ACTIVE`, `endDate` trở về giá trị ban đầu, `frozenDaysTotal == 0` |
  | 7 | Duyệt 26/11, set ON_HOLD (giả lập scheduler ngày 01/12), `endEarly(10/12)` | `status == ACTIVE`, `endDate` = gốc + số ngày đã bảo lưu (01/12 → 09/12 = 9 ngày) |

- [x] **7.3 (Tùy chọn) Test Scheduler** bằng Mockito: mock `HoldRequestRepository`, `MemberSubscriptionRepository`, `NotificationService`; kiểm tra:
  - Gói `ACTIVE` + đơn chưa tới ngày bắt đầu → **không** đổi trạng thái, **không** gửi thông báo.
  - Gói `ACTIVE` + `today == requestedStartDate` → chuyển `ON_HOLD`, gửi "Bắt đầu bảo lưu".
  - Gói `ON_HOLD` + đơn chưa tới ngày bắt đầu (dữ liệu cũ) → về `ACTIVE`, **không** gửi "Kết thúc bảo lưu".
  - Gói `ON_HOLD` + `today == requestedEndDate + 1` → về `ACTIVE`, gửi "Kết thúc bảo lưu".
  - Lưu ý: Scheduler đang tự gọi `LocalDate.now(...)`; để test được nên tách thành `updateHoldStatuses()` gọi `updateHoldStatuses(LocalDate today)` (method package-private).
- [x] **7.4 Chạy test:**
  ```powershell
  .\mvnw.cmd -f backend/gym-api/pom.xml test -Dtest=HoldRequestLifecycleTest
  ```

---

## Step 8: Kiểm thử thủ công end-to-end

- [ ] **8.1 Duyệt đơn có ngày bắt đầu ở tương lai**
  1. Member gửi đơn bảo lưu bắt đầu từ ngày mai (hoặc vài ngày sau).
  2. Admin vào web `hold-requests` → bấm "Phê duyệt".
  3. Kiểm tra DB: `member_subscriptions.status = 'ACTIVE'`, `end_date` đã cộng thêm, `hold_requests.status = 'APPROVED'`.
  4. Member vẫn **tạo được QR** và **check-in được**.
  5. Member nhận thông báo "…Gói tập vẫn hoạt động bình thường đến hết ngày …".
- [ ] **8.2 Mô phỏng tới ngày bắt đầu**
  - Cách nhanh: update `hold_requests.requested_start_date = CURRENT_DATE` rồi restart backend (scheduler chạy lúc khởi động).
  - Kỳ vọng: gói chuyển `ON_HOLD`, Member nhận "Bắt đầu bảo lưu", QR/Check-in bị chặn.
- [ ] **8.3 Duyệt đơn bắt đầu ngay hôm nay** → gói `ON_HOLD` ngay sau khi bấm duyệt.
- [ ] **8.4 Kết thúc bảo lưu sớm khi chưa bắt đầu** → gọi `POST /api/v1/members/{memberId}/hold/end-early`; gói vẫn `ACTIVE`, `end_date` trở về như trước khi duyệt.
- [ ] **8.5 Hết hạn bảo lưu** → update `requested_end_date = CURRENT_DATE - 1`, restart → gói về `ACTIVE`, nhận "Kết thúc bảo lưu".
- [ ] **8.6 Dữ liệu cũ** → tạo gói `ON_HOLD` với đơn `APPROVED` có `requested_start_date` ở tương lai, restart → gói về `ACTIVE`, không có thông báo "Kết thúc bảo lưu".

---

## Step 9: Hoàn tất

- [x] `HoldRequestLifecycleTest` pass toàn bộ (10/10 tests). *(Lưu ý: một số test cũ ở module `Receptionist*Test` đang fail sẵn do thay đổi logic mã nhân viên `LT-xxx` trước đó, không liên quan module bảo lưu).*
- [x] Rà lại diff: không còn chỗ nào set `SubscriptionStatus.ON_HOLD` mà không kiểm tra `requestedStartDate`
  ```powershell
  Get-ChildItem -Recurse src/main -Filter *.java | Select-String "SubscriptionStatus.ON_HOLD"
  ```
- [x] Cập nhật tài liệu `doc_prompt/Task_XuLyBaoLuu/checklist.md` (mục Phê duyệt) ghi chú: *"Gói chỉ chuyển sang Bảo lưu khi tới `requestedStartDate`; lúc duyệt chỉ gia hạn `endDate`."*
- [ ] Commit: `fix(hold): chỉ chuyển ON_HOLD khi tới ngày bắt đầu bảo lưu`
