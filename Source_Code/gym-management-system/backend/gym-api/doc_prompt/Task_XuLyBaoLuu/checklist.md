# Checklist & Hướng dẫn thực hiện Task: Quản lý bảo lưu (Freeze Management)

Tài liệu này cung cấp hướng dẫn lập trình chi tiết (step-by-step), bám sát hoàn toàn vào **đặc tả nghiệp vụ mới** để thực hiện tính năng Quản lý đơn xin bảo lưu của hội viên.

---

## 1. Tiếp nhận và hiển thị danh sách yêu cầu chờ xử lý

**Mục tiêu:** Hiển thị danh sách các đơn xin bảo lưu do Member gửi lên đang ở trạng thái chờ duyệt (`PENDING`), để Admin tiếp nhận. Trong thời gian này, tài khoản Member **chưa** chuyển sang trạng thái "Bảo lưu".

### Các bước thực hiện chi tiết:

- [ ] **Step 1: Định nghĩa DTO cho response**
  - **Hướng dẫn:** Tạo class `FreezeRequestResponseDTO` chứa các thông tin: `id`, `memberId`, `memberName`, `reason`, `startDate`, `endDate`, `status`, `createdAt`.
- [ ] **Step 2: Viết method truy vấn Repository và xử lý Service**
  - **Hướng dẫn:** Khai báo hàm `findByStatus` trong Repository lấy các đơn `PENDING`. Map dữ liệu sang DTO ở Service.
- [ ] **Step 3: Tạo Endpoint API**
  - **Hướng dẫn:** Tạo API `GET /api/v1/freeze-requests/pending` có hỗ trợ phân trang.

---

## 2. Bước 3 - Trường hợp 1: Admin Phê duyệt (Xác nhận)

**Mục tiêu:** Admin xác nhận yêu cầu. Hệ thống ghi nhận ngày, lưu thông tin Admin duyệt, tính toán lại thời hạn gói tập và gửi thông báo. Khi ở trạng thái "Bảo lưu", các tính năng check-in/PT sẽ bị chặn (do logic check gói tập `ON_HOLD` ở các API đó).

> **Lưu ý nghiệp vụ:** Gói chỉ chuyển sang Bảo lưu (`ON_HOLD`) khi tới `requestedStartDate` (nếu ngày bắt đầu ở tương lai thì giữ `ACTIVE` và để Scheduler tự bật vào 00:00 ngày `requestedStartDate`); lúc duyệt chỉ gia hạn `endDate`.

### Các bước thực hiện chi tiết:

- [ ] **Step 1: Cập nhật Entity DB**
  - **Hướng dẫn:** Đảm bảo bảng `FreezeRequest` có cột lưu thông tin Admin duyệt (vd: `approvedByAdminId`).
- [ ] **Step 2: Xây dựng logic phê duyệt ở Service layer**
  - **Hướng dẫn:** Thêm phương thức `approveRequest(Long id, Long currentAdminId)`. Gắn `@Transactional`.
  - **Chi tiết logic:**
  ```java
  @Transactional
  @Override
  public void approveRequest(Long id, Long adminId) {
      // 1. Tìm đơn bảo lưu
      FreezeRequest freezeRequest = freezeRequestRepository.findById(id)
              .orElseThrow(() -> new ResourceNotFoundException("Đơn không tồn tại"));
      if (freezeRequest.getStatus() != FreezeRequestStatus.PENDING) {
          throw new BadRequestException("Chỉ duyệt đơn đang chờ");
      }

      // 2. Cập nhật trạng thái Member thành "BẢO LƯU" (FROZEN)
      Member member = freezeRequest.getMember();
      member.setStatus(MemberStatus.FROZEN);
      memberRepository.save(member);

      // 3. Tính toán gia hạn thời hạn Membership theo công thức chuẩn
      MemberMembership membership = memberMembershipRepository.findActiveByMemberId(member.getId())
              .orElseThrow(() -> new ResourceNotFoundException("Không có gói tập hợp lệ"));

      // Bước 3.1: Số ngày còn lại trước lúc bảo lưu
      // (Từ ngày bắt đầu bảo lưu + 1 ngày cho đến ngày hết hạn cũ)
      LocalDate nextDayOfFreezeStart = freezeRequest.getStartDate().plusDays(1);
      long remainingDays = ChronoUnit.DAYS.between(nextDayOfFreezeStart, membership.getExpirationDate());

      // Bước 3.2: Thời điểm bắt đầu lại gói tập sau khi bảo lưu hoàn tất
      LocalDate newStartAfterFreeze = freezeRequest.getEndDate().plusDays(1);

      // Bước 3.3: Thời hạn mới của gói tập
      LocalDate newExpirationDate = newStartAfterFreeze.plusDays(remainingDays);
      
      membership.setExpirationDate(newExpirationDate);
      memberMembershipRepository.save(membership);

      // 4. Lưu thông tin duyệt vào đơn yêu cầu
      freezeRequest.setStatus(FreezeRequestStatus.APPROVED);
      freezeRequest.setApprovedByAdminId(adminId); // Lưu Admin thực hiện
      freezeRequestRepository.save(freezeRequest);

      // 5. Gửi thông báo cho Member
      String message = String.format("Yêu cầu bảo lưu tài khoản từ %s đến %s của bạn đã được duyệt.", 
                                      freezeRequest.getStartDate(), freezeRequest.getEndDate());
      notificationService.sendNotification(member.getId(), "Phê duyệt bảo lưu", message);
  }
  ```
- [ ] **Step 3: Tạo Endpoint API**
  - **Hướng dẫn:** API `PUT /api/v1/freeze-requests/{id}/approve`. Extract ID của Admin từ JWT token (Security Context) và truyền vào Service.

---

## 3. Bước 3 - Trường hợp 2: Admin Từ chối

**Mục tiêu:** Admin không chấp nhận, yêu cầu chuyển sang trạng thái "Từ chối", tài khoản Member giữ nguyên trạng thái hiện tại, lưu lý do và gửi thông báo.

### Các bước thực hiện chi tiết:

- [ ] **Step 1: Logic từ chối ở Service**
  - **Hướng dẫn:** 
    1. Chuyển trạng thái đơn sang `REJECTED`.
    2. Cập nhật trường `rejectionReason`.
    3. **Trạng thái Member KHÔNG thay đổi** (Giữ nguyên).
    4. Gửi thông báo cho Member kèm lý do từ chối.
  ```java
  @Transactional
  @Override
  public void rejectRequest(Long id, RejectFreezeRequestDTO requestDto) {
      FreezeRequest freezeRequest = freezeRequestRepository.findById(id).orElseThrow(...);
      // Logic kiểm tra PENDING...
      
      freezeRequest.setStatus(FreezeRequestStatus.REJECTED);
      freezeRequest.setRejectionReason(requestDto.getRejectReason());
      freezeRequestRepository.save(freezeRequest);

      // Trạng thái Member giữ nguyên, chỉ gửi thông báo
      String message = "Yêu cầu bảo lưu bị từ chối. Lý do: " + requestDto.getRejectReason();
      notificationService.sendNotification(freezeRequest.getMember().getId(), "Từ chối bảo lưu", message);
  }
  ```
- [ ] **Step 2: Tạo Endpoint API**
  - **Hướng dẫn:** API `PUT /api/v1/freeze-requests/{id}/reject` với `RequestBody` chứa lý do từ chối.

---

## 4. Bước 5: Hết thời gian bảo lưu (Hệ thống chạy tự động)

**Mục tiêu:** Khi đến ngày kết thúc, hệ thống tự động kiểm tra, chuyển trạng thái Member từ "Bảo lưu" sang "Đang hoạt động" (Admin không cần làm thủ công) và gửi thông báo.

### Các bước thực hiện chi tiết:

- [ ] **Step 1: Tạo Scheduled Task (Cron Job)**
  - **Hướng dẫn:** Sử dụng `@Scheduled` của Spring Boot để quét mỗi ngày 1 lần vào nửa đêm (hoặc 1h sáng).
  - **Chi tiết:**
  ```java
  @Component
  public class FreezeRequestScheduler {
      @Scheduled(cron = "0 0 0 * * *") // Chạy lúc 00:00:00 mỗi ngày
      @Transactional
      public void autoUnfreezeMembers() {
          LocalDate today = LocalDate.now();
          // Truy vấn các đơn bảo lưu ĐÃ DUYỆT (APPROVED) và ngày kết thúc <= hôm nay
          List<FreezeRequest> expiredRequests = freezeRequestRepository.findExpiredApprovedRequests(today);
          
          for (FreezeRequest req : expiredRequests) {
              Member member = req.getMember();
              // Tự động cập nhật về Đang hoạt động
              member.setStatus(MemberStatus.ACTIVE);
              memberRepository.save(member);
              
              // Đánh dấu đơn này đã kết thúc quá trình (COMPLETED)
              req.setStatus(FreezeRequestStatus.COMPLETED); 
              freezeRequestRepository.save(req);

              // Gửi thông báo
              String msg = "Thời gian bảo lưu của bạn đã kết thúc. Tài khoản đã được chuyển sang trạng thái Đang hoạt động.";
              notificationService.sendNotification(member.getId(), "Kết thúc bảo lưu", msg);
          }
      }
  }
  ```
- [ ] **Step 2: Enable Scheduling**
  - **Hướng dẫn:** Đảm bảo class cấu hình chính của Spring Boot (class có `@SpringBootApplication`) đã được thêm annotation `@EnableScheduling`.

---

## 5. Giao diện (Frontend) - Admin thao tác xử lý

**Mục tiêu:** Xây dựng giao diện trên Admin Dashboard để Admin tiếp nhận yêu cầu và thao tác Phê duyệt/Từ chối.

### Các bước thực hiện chi tiết:

- [ ] **Step 1: Thêm Tab/Menu "Bảo lưu"**
  - **Hướng dẫn:** Thêm menu "Quản lý bảo lưu" vào Sidebar, trỏ tới route `/admin/freeze-requests`.
- [ ] **Step 2: Thiết kế Bảng (Table) danh sách**
  - **Hướng dẫn:** Gọi API Get Pending, hiển thị thông tin Member, thời gian xin bảo lưu và 2 nút hành động (Xanh: Duyệt, Đỏ: Từ chối).
- [ ] **Step 3: Tích hợp logic Phê duyệt**
  - **Hướng dẫn:** Click "Duyệt" -> Bật Confirm Dialog -> Gọi API Approve -> Reload Data & Báo Toast thành công.
- [ ] **Step 4: Tích hợp logic Từ chối**
  - **Hướng dẫn:** Click "Từ chối" -> Bật Modal nhập Lý do -> Gọi API Reject (kèm reason) -> Reload Data & Báo Toast.
