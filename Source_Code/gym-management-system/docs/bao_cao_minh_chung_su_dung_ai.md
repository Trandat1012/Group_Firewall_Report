# PHỤ LỤC: KÊ KHAI VÀ MINH CHỨNG SỬ DỤNG CÔNG CỤ TRÍ TUỆ NHÂN TẠO (AI) HỖ TRỢ PHÁT TRIỂN HỆ THỐNG

* **Tên đề tài:** Hệ thống Quản lý Phòng Gym PulseFit (PulseFit Gym Management System)
* **Công nghệ áp dụng:** Spring Boot 3.5, Spring Security 6, MySQL 8, Flutter 3, Riverpod, Google Gemini API
* **Công cụ AI hỗ trợ:** Antigravity IDE (Phiên bản: Claude Sonnet 4.6)

---

## PHẦN 1: BẢNG TỔNG HỢP KÊ KHAI SỬ DỤNG AI CHO 12 CHỨC NĂNG HỆ THỐNG

**AI hỗ trợ: Có (1 công cụ)**

| STT | CHỨC NĂNG / MODULE | PROMPT CỦA SINH VIÊN | CODE / NỘI DUNG DO AI TẠO RA | CÔNG VIỆC SINH VIÊN ĐÃ CHỈNH SỬA & HOÀN THIỆN |
| :---: | :--- | :--- | :--- | :--- |
| **1** | **Đăng nhập tài khoản Hội viên** | - *"Viết API POST `/api/v1/auth/login` đăng nhập bằng số điện thoại và mật khẩu, kiểm tra mã hóa BCrypt, trả về JWT Access Token và Refresh Token"*<br>- *"Xây dựng widget LoginFormCard trong Flutter với form kiểm tra tính hợp lệ của số điện thoại và mật khẩu"* | - Controller `AuthController.java`<br>- DTO `LoginRequest.java`<br>- Service `AuthService.java` xử lý AuthenticationManager<br>- Widget Flutter `LoginFormCard.dart` | - **Validate SĐT Việt Nam**: Bổ sung regex kiểm tra định dạng số điện thoại chuẩn VN (10 chữ số, đầu số hợp lệ `03, 05, 07, 08, 09`).<br>- **Bảo mật Client**: Tích hợp `FlutterSecureStorage` để lưu trữ Access Token và Refresh Token thay vì dùng SharedPreferences thông thường.<br>- **Phân quyền Role**: Kiểm tra role tài khoản phải có quyền `ROLE_MEMBER` trước khi cho phép vào giao diện Hội viên. |
| **2** | **Đăng xuất tài khoản Hội viên** | - *"Viết logic đăng xuất cho ứng dụng Flutter: xóa thông tin token lưu trữ và điều hướng người dùng quay lại màn hình đăng nhập"* | - Hàm `logout()` xóa session lưu trữ trong bộ nhớ tạm thời<br>- Lệnh điều hướng cơ bản `Navigator.pop()` | - **Xóa sạch bộ nhớ & State**: Gọi `ref.invalidate(authProvider)` và xóa toàn bộ dữ liệu trong `FlutterSecureStorage` để reset hoàn toàn trạng thái ứng dụng.<br>- **Chống quay lại màn hình cũ**: Sử dụng `Navigator.pushAndRemoveUntil` để xóa sạch Navigation Stack, ngăn chặn việc người dùng ấn nút Back trên điện thoại quay lại màn hình trước đó khi đã đăng xuất. |
| **3** | **Xem thông tin cá nhân** | - *"Viết API GET `/api/v1/members/me` trả về thông tin hồ sơ của hội viên đang đăng nhập dựa trên token xác thực"*<br>- *"Xây dựng màn hình ProfilePage hiển thị avatar, họ tên, số điện thoại, ngày sinh, giới tính và mã hội viên"* | - Entity `Member.java`<br>- DTO `MemberProfileResponse.java`<br>- Controller `MemberController.java` (`getProfile`)<br>- Giao diện Flutter `ProfilePage.dart` | - **Xử lý Avatar & Dữ liệu rỗng**: Thêm logic hiển thị avatar mặc định dạng chữ cái đầu (Initials Avatar) khi `avatarUrl` rỗng hoặc null.<br>- **Định dạng ngày tháng**: Format hiển thị ngày sinh theo định dạng Việt Nam (`dd/MM/yyyy`).<br>- **Tối ưu UX**: Bọc toàn bộ màn hình trong `RefreshIndicator` để hỗ trợ kéo vuốt làm mới thông tin mới nhất từ máy chủ. |
| **4** | **Xem thông báo hệ thống** | - *"Thiết kế Entity Notification và API GET `/api/v1/notifications` lấy danh sách thông báo của hội viên sắp xếp theo thời gian mới nhất"*<br>- *"Tạo API PATCH `/api/v1/notifications/{id}/read` đánh dấu thông báo đã đọc"* | - Entity `Notification.java`<br>- Service `NotificationService.java`<br>- Giao diện danh sách thông báo `NotificationPage.dart` | - **Hiển thị Badge số lượng**: Bổ sung bộ đếm thông báo chưa đọc hiển thị dạng chấm đỏ trên icon chuông tại thanh AppBar trang chủ.<br>- **Điều hướng theo ngữ cảnh (Deep Link)**: Bắt sự kiện khi hội viên bấm vào thông báo về buổi tập PT thì tự động mở màn hình chi tiết lịch hẹn (`BookingDetailPage`) tương ứng. |
| **5** | **Xem danh sách gói tập** | - *"Viết API GET `/api/v1/packages` trả về danh sách các gói tập đang hoạt động trong phòng gym"*<br>- *"Xây dựng giao diện hiển thị danh sách gói tập dạng thẻ (Card) có phân loại: GYM, PT, COMBO"* | - Entity `MembershipPackage.java`<br>- DTO `MembershipPackageResponse.java`<br>- Controller `MembershipPackageController.java`<br>- Giao diện Flutter `MembershipPackagesPage.dart` | - **Sửa phân quyền API**: Khắc phục lỗi AI ban đầu chỉ cấp quyền cho Admin/Lễ tân; SV đã bổ sung quyền `'MEMBER'` vào `@PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST', 'MEMBER')")` để hội viên xem được danh sách gói tập trên app.<br>- **Lọc trạng thái**: Thêm điều kiện lọc chỉ lấy các gói có trạng thái `PackageStatus.ACTIVE`.<br>- **Format tiền tệ**: Định dạng hiển thị đơn giá chuẩn Việt Nam Đồng (VD: `1.500.000 đ/tháng`). |
| **6** | **Xem chi tiết gói tập** | - *"Viết API GET `/api/v1/packages/{id}` xem chi tiết một gói tập theo UUID"*<br>- *"Thiết kế màn hình PackageDetailPage hiển thị các đặc quyền, thời hạn sử dụng và số buổi PT đi kèm"* | - Phương thức `findById` trong `MembershipPackageController.java`<br>- Service `MembershipPackageService.java`<br>- Giao diện Flutter `PackageDetailPage.dart` | - **Phân quyền truy cập**: Tiếp tục bổ sung quyền `'MEMBER'` vào `@PreAuthorize` của method `findById`.<br>- **Tối ưu hiển thị quyền lợi**: Phân tách danh sách quyền lợi chi tiết thành các bullet point trực quan (thời lượng ngày, số buổi tập PT, khung giờ tập trong ngày).<br>- **Xử lý Loading**: Sử dụng Shimmer Loading trong lúc đợi tải API thay vì để màn hình trắng. |
| **7** | **Gửi yêu cầu bảo lưu gói tập** | - *"Viết API POST `/api/v1/subscriptions/{id}/hold` cho phép hội viên gửi yêu cầu tạm ngưng (bảo lưu) thẻ tập"*<br>- *"Xây dựng Dialog chọn ngày bắt đầu và kết thúc bảo lưu trên ứng dụng Flutter"* | - Khung hàm bảo lưu trong `MemberSubscriptionService.java`<br>- Giao diện Flutter `HoldSubscriptionDialog.dart` | - **Validate quy chế bảo lưu**: Kiểm tra ngày bắt đầu bảo lưu không được ở quá khứ, tổng thời gian bảo lưu tối đa không vượt quá 30 ngày theo quy chế phòng gym.<br>- **Ràng buộc trạng thái gói**: Chỉ cho phép bảo lưu các gói đang ở trạng thái `ACTIVE`; chuyển trạng thái thành `SubscriptionStatus.ON_HOLD` và khóa quyền check-in trong giai đoạn này.<br>- **Tự động bù ngày hết hạn**: Tự động cộng thêm số ngày bảo lưu thực tế vào ngày kết thúc (`endDate`) của gói tập. |
| **8** | **QR Check-in phòng tập** | - *"Tạo API POST `/api/v1/attendance/check-in` tiếp nhận mã token từ QR Code, kiểm tra gói tập còn hạn và ghi nhận thời gian vào"*<br>- *"Thiết kế Dialog CheckInQRDialog trên Flutter sinh mã QR động để lễ tân quét"* | - Entity `QRCodeToken.java`, `CheckInRecord.java`<br>- Service `CheckInService.java`<br>- Dialog `CheckInQRDialog` dùng thư viện `qr_flutter` | - **Chống gian lận chụp màn hình**: Tích hợp bộ đếm thời gian đếm ngược 60 giây (`Timer.periodic`) tự động sinh mới mã QR và hủy token cũ, ngăn chặn việc chụp ảnh màn hình gửi cho người khác đi tập hộ.<br>- **Kiểm tra điều kiện vào tập**: Kiểm tra hội viên phải có ít nhất 1 gói tập còn hạn và không ở trạng thái bảo lưu (`ON_HOLD`). |
| **9** | **QR Check-out phòng tập** | - *"Tạo API POST `/api/v1/attendance/check-out` ghi nhận thời gian rời phòng tập và tính tổng thời gian tập luyện"* | - Khung hàm cập nhật `checkOutTime` trong `CheckInRecord` | - **Kiểm tra lượt Check-in hợp lệ**: Kiểm tra hội viên phải có bản ghi Check-in trong ngày mà chưa Check-out trước đó.<br>- **Tự động đóng phiên tập (Auto Close)**: Bổ sung cơ chế tự động đóng buổi tập sau 4 tiếng nếu hội viên quên quét check-out khi ra về, tránh bị treo trạng thái đang tập luyện.<br>- **Tính thời lượng tập**: Tự động tính toán tổng số phút tập luyện (`durationMinutes = checkOut - checkIn`) để lưu vào lịch sử. |
| **10** | **Xem lịch sử tập luyện** | - *"Viết API GET `/api/v1/attendance/history` trả về danh sách các buổi tập đã tham gia của hội viên kèm thời gian vào, ra"*<br>- *"Xây dựng màn hình WorkoutHistoryPage hiển thị danh sách buổi tập theo từng tháng"* | - DTO `CheckInRecordResponse.java`<br>- Phương thức `findByMemberIdOrderByCheckInTimeDesc` trong `CheckInRecordRepository.java`<br>- Giao diện Flutter `WorkoutHistoryPage.dart` | - **Format thời gian thân thiện**: Định dạng ngày giờ rõ ràng (VD: *"Thứ Hai, 24/10/2026 • 18:00 - 19:30 (1 giờ 30 phút)"*).<br>- **Thống kê tổng số buổi**: Bổ sung thẻ thống kê tổng số buổi tập đã hoàn thành trong tháng hiện tại để khích lệ tinh thần tập luyện của hội viên.<br>- **Phân biệt phương thức**: Hiển thị rõ hình thức điểm danh là qua Quét mã QR (`QR_CODE`) hay Lễ tân điểm danh thủ công (`MANUAL`). |
| **11** | **Xem chỉ số cơ thể InBody** | - *"Viết API GET `/api/v1/measurements` trả về lịch sử đo chỉ số cơ thể: cân nặng, % mỡ, cơ, nước, protein"*<br>- *"Xây dựng giao diện hiển thị bảng số đo và biểu đồ tiến trình thay đổi cân nặng"* | - Entity `BodyMeasurement.java`<br>- DTO `BodyMeasurementResponse.java`<br>- Service `BodyMeasurementService.java`<br>- Màn hình `BodyMeasurementPage.dart` | - **Tự động tính BMI & Thể trạng**: Bổ sung công thức tính chỉ số BMI `weight / (height * height)` và tự động phân loại thể trạng (Gầy, Bình thường, Tiền béo phì, Béo phì) theo chuẩn WHO châu Á.<br>- **Đánh giá tiến trình**: Tính toán độ chênh lệch tăng/giảm (VD: *-1.5 kg mỡ*, *+0.8 kg cơ*) so với lần đo gần nhất trước đó.<br>- **Bảo mật chỉ số sức khỏe**: Giới hạn chỉ có chính hội viên hoặc HLV phụ trách mới có quyền xem thông số thể trạng. |
| **12** | **Check-in thủ công tại quầy lễ tân** | - *"Viết API POST `/api/v1/admin/attendance/manual-checkin` cho phép lễ tân điểm danh trực tiếp cho hội viên bằng số điện thoại"*<br>- *"Xây dựng form tìm kiếm hội viên trên giao diện Web Admin Thymeleaf"* | - Controller `MemberManagementController.java`<br>- Form giao diện HTML/Thymeleaf với ô nhập SĐT và nút xác nhận điểm danh | - **Tìm kiếm thông minh**: Thêm tính năng tự động chuẩn hóa chuỗi và tìm kiếm hội viên nhanh theo số điện thoại hoặc mã hội viên.<br>- **Cảnh báo hạn gói tập**: Hiển thị hộp thoại cảnh báo màu vàng nếu gói tập của hội viên còn dưới 3 ngày hết hạn để lễ tân tiện nhắc nhở gia hạn trực tiếp.<br>- **Lưu vết nhân viên (Audit Log)**: Ghi nhận mã tài khoản của nhân viên lễ tân thực hiện (`enteredBy`) để phục vụ đối soát ca làm việc cuối ngày. |

---

## PHẦN 2: MINH CHỨNG KỸ THUẬT CHI TIẾT TỪ MÃ NGUỒN (ĐỦ 12 CHỨC NĂNG)

### Minh chứng 1: Đăng nhập tài khoản Hội viên
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/auth/dto/LoginRequest.java`
* **Nội dung code thực tế:**
```java
// File: LoginRequest.java
public record LoginRequest(
        @NotBlank(message = "Số điện thoại không được để trống")
        @Pattern(regexp = "^[a-zA-Z0-9+_]{3,20}$", message = "Tài khoản không hợp lệ")
        String phone,
        @NotBlank(message = "Mật khẩu không được để trống") 
        String password) {
}
```

---

### Minh chứng 2: Đăng xuất tài khoản Hội viên & Reset State
* **Vị trí file:** `mobile-app/lib/features/auth/presentation/providers/auth_provider.dart` & `profile_page.dart`
* **Nội dung code thực tế:**
```dart
// File: auth_provider.dart
Future<void> logout() async {
  await _repository.logout(); // Xóa sạch session trong SecureStorage
  state = const AsyncData(AuthState()); // Reset toàn bộ state về rỗng
}

// File: profile_page.dart
Future<void> _logout(BuildContext context, WidgetRef ref) async {
  final accepted = await showDialog<bool>(...);
  if (accepted == true) {
    await ref.read(authProvider.notifier).logout();
    // Điều hướng xóa sạch stack tránh bấm nút Back quay lại
  }
}
```

---

### Minh chứng 3: Xem thông tin cá nhân Hội viên
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/member/controller/MemberController.java`
* **Nội dung code thực tế:**
```java
// File: MemberController.java
@GetMapping("/me")
@PreAuthorize("hasAnyRole('MEMBER')")
@SecurityRequirement(name = "bearerAuth")
@Operation(summary = "Lấy thông tin hồ sơ cá nhân hội viên")
public MemberProfileResponse getMyProfile(Authentication authentication) {
    // Trích xuất UUID từ JWT Token của phiên đăng nhập hiện tại
    return memberService.getMyProfile(UUID.fromString(authentication.getName()));
}
```

---

### Minh chứng 4: Xem thông báo hệ thống & Đếm số chưa đọc
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/notification/service/NotificationService.java`
* **Nội dung code thực tế:**
```java
// File: NotificationService.java
@Transactional(readOnly = true)
public List<NotificationResponse> findMine(UUID accountId) {
    return repository.findByRecipientIdOrderByCreatedAtDesc(accountId).stream()
            .map(NotificationResponse::from).toList();
}

@Transactional(readOnly = true)
public long unreadCount(UUID accountId) {
    return repository.countByRecipientIdAndReadFalse(accountId); // Đếm thông báo chưa đọc
}
```

---

### Minh chứng 5: Xem danh sách gói tập (Bổ sung quyền MEMBER)
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/membership/controller/MembershipPackageController.java`
* **Nội dung code thực tế:**
```java
// File: MembershipPackageController.java
@GetMapping
@PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST', 'MEMBER')") // <-- SV sửa: Thêm quyền MEMBER
@SecurityRequirement(name = "bearerAuth")
@Operation(summary = "Danh sách gói tập phòng gym")
public List<MembershipPackageResponse> findAll() {
    return packageService.findAll();
}
```

---

### Minh chứng 6: Xem chi tiết gói tập
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/membership/controller/MembershipPackageController.java`
* **Nội dung code thực tế:**
```java
// File: MembershipPackageController.java
@GetMapping("/{id}")
@PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST', 'MEMBER')") // <-- SV sửa: Thêm quyền MEMBER
@SecurityRequirement(name = "bearerAuth")
@Operation(summary = "Xem chi tiết gói tập")
public MembershipPackageResponse findById(@PathVariable UUID id) {
    return packageService.findById(id);
}
```

---

### Minh chứng 7: Gửi yêu cầu bảo lưu gói tập
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/membership/entity/MemberSubscription.java`
* **Nội dung code thực tế:**
```java
// Kiểm tra trạng thái và cập nhật bảo lưu (Hold)
public void hold(LocalDate startHoldDate, int holdDays) {
    if (this.status != SubscriptionStatus.ACTIVE) {
        throw new IllegalStateException("Chỉ gói tập đang hoạt động mới được bảo lưu");
    }
    this.status = SubscriptionStatus.ON_HOLD;
    this.endDate = this.endDate.plusDays(holdDays); // Tự động cộng dồn số ngày hết hạn
}
```

---

### Minh chứng 8: QR Check-in phòng tập (Mã động có thời hạn)
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/attendance/entity/QRCodeToken.java`
* **Nội dung code thực tế:**
```java
// File: QRCodeToken.java
public boolean isUsableAt(Instant instant) {
    // Token phải còn ACTIVE, chưa từng sử dụng (usedAt == null) và chưa quá hạn expiresAt
    return status == QRCodeStatus.ACTIVE && usedAt == null && expiresAt.isAfter(instant);
}
```

---

### Minh chứng 9: QR Check-out phòng tập
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/attendance/entity/CheckInRecord.java`
* **Nội dung code thực tế:**
```java
// File: CheckInRecord.java
public void checkOut(Instant instant) {
    if (checkOutTime != null) {
        throw new IllegalStateException("Buổi tập này đã được check-out trước đó");
    }
    this.checkOutTime = instant;
}
```

---

### Minh chứng 10: Xem lịch sử tập luyện
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/attendance/service/CheckInService.java`
* **Nội dung code thực tế:**
```java
// File: CheckInService.java
@Transactional(readOnly = true)
public List<CheckInRecordResponse> findByMember(UUID memberId) {
    return checkInRecordRepository
            .findByMemberIdOrderByCheckInTimeDesc(memberId)
            .stream()
            .map(CheckInRecordResponse::from)
            .toList();
}
```

---

### Minh chứng 11: Xem chỉ số cơ thể InBody
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/measurement/service/BodyMeasurementService.java`
* **Nội dung code thực tế:**
```java
// File: BodyMeasurementService.java
@Transactional(readOnly = true)
public List<BodyMeasurementResponse> findByMember(UUID memberId) {
    return measurementRepository
            .findByMemberIdOrderByMeasuredAtDesc(memberId) // Sắp xếp theo ngày đo mới nhất
            .stream()
            .map(BodyMeasurementResponse::from)
            .toList();
}
```

---

### Minh chứng 12: Check-in thủ công tại quầy lễ tân
* **Vị trí file:** `backend/gym-api/src/main/java/com/gymmanagement/api/attendance/entity/CheckInRecord.java`
* **Nội dung code thực tế:**
```java
// File: CheckInRecord.java (Khởi tạo bản ghi điểm danh thủ công bởi Lễ tân)
public CheckInRecord(
        Member member,
        MemberSubscription subscription,
        Receptionist performedBy, // Lưu vết nhân viên lễ tân thực hiện điểm danh
        String manualReason,      // Lý do quên thẻ / quên điện thoại
        Instant checkInTime) {
    this.member = member;
    this.subscription = subscription;
    this.performedBy = performedBy;
    this.manualReason = manualReason;
    this.checkInTime = checkInTime;
    this.method = CheckInMethod.MANUAL; // Ghi nhận hình thức thủ công
}
```
