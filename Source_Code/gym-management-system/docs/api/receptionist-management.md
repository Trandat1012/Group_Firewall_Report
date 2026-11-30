# Quản lý lễ tân

## Sử dụng trên Web Admin

1. Đăng nhập bằng admin, mở **Quản lý lễ tân** trong sidebar (`/admin/receptionists`).
2. Chọn **Thêm lễ tân**, nhập họ tên, điện thoại, email, mã nhân viên và ngày vào làm.
3. Lưu hồ sơ. Hệ thống tạo tài khoản RECEPTIONIST và mật khẩu tạm. Nếu gửi email chưa thành công, màn chi tiết xác nhận tài khoản đã được tạo và hướng dẫn cấp lại mật khẩu; không tạo hồ sơ lần nữa.
4. Lễ tân đăng nhập tại `/login`, đổi mật khẩu trên `/staff/change-password`, sau đó dùng cổng `/staff`.
5. Từ trang chi tiết, admin chỉnh sửa, ngừng/kích hoạt tài khoản hoặc cấp lại mật khẩu. Các thao tác trạng thái và mật khẩu cần xác nhận trên giao diện.

Màn quản lý lễ tân không yêu cầu hoặc hiển thị ca làm. Danh sách có liên kết **Xem chi tiết →**; thao tác chỉnh sửa hồ sơ nằm ở trang chi tiết. API vẫn hỗ trợ trường shift tùy chọn để tương thích dữ liệu hiện có; bỏ qua trường này khi sửa hồ sơ sẽ giữ giá trị cũ.

## Email

- `MAIL_DELIVERY=smtp` sử dụng các cấu hình `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` trong cấu hình hiện có.
- `MAIL_DELIVERY=console` chỉ mô phỏng thông báo, không gửi hoặc ghi mật khẩu ra log. UI/API không báo đã gửi email trong chế độ này.
- Tạo tài khoản hoặc cấp lại mật khẩu commit trước khi gửi email. Gửi email lỗi không rollback tài khoản/mật khẩu; admin có thể cấp lại mật khẩu sau khi xử lý SMTP.
- Mật khẩu tạm không xuất hiện trong response, danh sách hoặc chi tiết.

## API dành riêng ADMIN

Các ID bên dưới là UUID của hồ sơ Receptionist, khác UUID của tài khoản AppUser.

- `GET /api/v1/receptionists`: query tìm theo tên/điện thoại/email/mã nhân viên; accountStatus = ACTIVE, INACTIVE hoặc LOCKED; shift lọc chính xác ca làm; page bắt đầu từ 0, size mặc định 15, tối đa 100.
- `GET /api/v1/receptionists/{id}`: chi tiết.
- `POST /api/v1/receptionists`: tạo hồ sơ, trả HTTP 201.
- `PUT /api/v1/receptionists/{id}`: cập nhật hồ sơ.
- `PATCH /api/v1/receptionists/{id}/active-status`: body `{"active":true}` hoặc `{"active":false}`.
- `POST /api/v1/receptionists/{id}/reset-password`: tạo mật khẩu tạm mới.

Payload tạo/cập nhật:

```json
{
  "fullName": "Nguyễn An",
  "phone": "0901234567",
  "email": "an@example.com",
  "employeeCode": "LT-001",
  "hireDate": "2026-01-01"
}
```

Tạo/cấp lại mật khẩu trả đối tượng gồm `receptionist`, `emailSent`, `message`. Các API không cho client đặt role. Điện thoại/email phải duy nhất trong toàn hệ thống; mã nhân viên phải duy nhất trong staff, bao gồm mã của admin.

Danh sách trả `content`, `number`, `totalPages`, `totalElements`, `first`, `last`, sắp xếp mã nhân viên rồi ID. ACTIVE nghĩa là enabled và không locked; INACTIVE nghĩa là disabled; LOCKED có thể bao gồm tài khoản disabled.

## Trạng thái và phiên đăng nhập

- Ngừng hoạt động giữ hồ sơ và liên kết lịch sử check-in, vô hiệu hóa access token/session hiện tại và xóa refresh token. Kích hoạt lại không khôi phục các token cũ, không tự mở khóa tài khoản.
- Cấp lại mật khẩu tăng phiên bản thông tin xác thực, thu hồi refresh token, bắt buộc đổi mật khẩu; không tự kích hoạt hoặc mở khóa tài khoản.
- Web portal kiểm tra trạng thái tài khoản và phiên bản thông tin xác thực trước khi xử lý các trang admin/staff.
- Lễ tân có mật khẩu tạm bị chặn API nghiệp vụ với `PASSWORD_CHANGE_REQUIRED`; vẫn có thể gọi auth/me, auth/change-password và auth/logout.
- Form web có CSRF; API vẫn dùng JWT và kiểm tra quyền ADMIN.

## Cập nhật schema và kiểm chứng

Bổ sung `user_accounts.credential_version BIGINT NOT NULL DEFAULT 0`. Cấu hình development hiện dùng Hibernate `ddl-auto=update`, nên schema được bổ sung khi khởi động. Với môi trường dùng migration thủ công, áp dụng một lần trước khi chạy phiên bản mới:

```sql
ALTER TABLE user_accounts
    ADD COLUMN credential_version BIGINT NOT NULL DEFAULT 0;
```

Token cũ chưa có claim credentialVersion được coi là phiên bản 0, vẫn tương thích nếu tài khoản chưa bị thu hồi.

Đã kiểm thử nghiệp vụ, JWT, phân quyền web/API, render Thymeleaf và lưu/truy vấn mô hình JOINED trên H2 riêng cho test. H2 là dependency test, ứng dụng tiếp tục dùng MySQL. Chưa kiểm chứng SMTP hoặc MySQL thực tế trong lần triển khai mã nguồn này.
