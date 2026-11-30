# Kế hoạch quản lý lễ tân cho Admin

Ngày lập: 04/10/2026. Trạng thái: phiên bản đầu đã triển khai; xem `docs/api/receptionist-management.md` để biết hành vi thực tế. Đã bỏ ca làm khỏi giao diện quản lý lễ tân theo yêu cầu. Lịch phân ca và các chức năng ở mục mở rộng chưa triển khai.

## 1. Mục tiêu và cơ sở hiện có

Admin quản lý hồ sơ và tài khoản nhân viên lễ tân trên Web Admin Spring Boot/Thymeleaf. Phạm vi ban đầu là quản lý nhân sự lễ tân; lịch phân ca theo ngày và nghiệp vụ tại quầy là các phần mở rộng riêng.

Dự án hiện có:

- `UserRole.RECEPTIONIST` và cổng `/staff/**`; `/admin/**` chỉ dành cho ADMIN.
- `AppUser`: điện thoại, email, tên hiển thị, mật khẩu, enabled, locked, mustChangePassword.
- `Staff`: account, mã nhân viên duy nhất, ngày vào làm; kế thừa JOINED.
- `Receptionist`: kế thừa Staff, có trường shift dạng chuỗi tối đa 100 ký tự.
- `ReceptionistRepository`: tìm hồ sơ theo accountId, chưa có truy vấn tìm kiếm/phân trang chuyên biệt.
- Mẫu quản lý PT có thể tham khảo về controller, form, template và cấp mật khẩu tạm.
- Check-in có liên kết đến Receptionist; cần giữ hồ sơ để bảo toàn lịch sử.
- Sidebar chưa có mục quản lý lễ tân. Cấu hình hiện dùng Hibernate ddl-auto=update.

## 2. Chức năng phiên bản đầu

### Danh sách

- Thêm mục “Quản lý lễ tân” trong sidebar, chỉ hiển thị cho admin.
- Cột: mã nhân viên, họ tên, điện thoại, email, ngày vào làm, trạng thái tài khoản, liên kết Xem chi tiết →.
- Tìm theo mã nhân viên/họ tên/điện thoại/email; lọc trạng thái; phân trang 15 dòng, sắp xếp ổn định.
- Danh sách dẫn đến trang chi tiết để chỉnh sửa, ngừng/kích hoạt tài khoản, đặt lại mật khẩu.
- Có trạng thái danh sách trống và thông báo lỗi/thành công rõ ràng.

### Thêm mới và chỉnh sửa

- Bắt buộc: họ tên, điện thoại, email, mã nhân viên, ngày vào làm.
- Dùng displayName làm họ tên; không tạo thêm cột trùng dữ liệu.
- API giữ shift tùy chọn để tương thích dữ liệu cũ; form quản lý hồ sơ không nhập ca làm.
- Email chuẩn hóa chữ thường; mã nhân viên chuẩn hóa chữ hoa; trim dữ liệu nhập.
- Điện thoại và email duy nhất trong toàn bộ user_accounts; mã nhân viên duy nhất trong toàn bộ staff, gồm cả admin. Không chỉ kiểm tra trong receptionists.
- Mã nhân viên tối đa 30, họ tên tối đa 120, email tối đa 255, điện thoại tối đa 20, ca tối đa 100 ký tự; định dạng điện thoại theo quy ước hiện có của hệ thống.
- Ngày vào làm không ở tương lai trong phiên bản đầu; hỗ trợ nhân viên chưa nhận việc sẽ là yêu cầu mở rộng.
- Role cố định RECEPTIONIST ở server; form không cho chọn role.
- Tạo AppUser và Receptionist trong cùng transaction; ràng buộc database xử lý cả trường hợp hai yêu cầu tạo đồng thời.
- Cấp mật khẩu tạm bằng bộ sinh hiện có, mã hóa trước khi lưu, đặt mustChangePassword=true. Bổ sung email dành cho lễ tân; không dùng nội dung email PT.
- Không hiện mật khẩu trong danh sách/chi tiết hoặc ghi vào log nghiệp vụ. Email gửi sau commit; gửi lỗi phải báo tài khoản đã tạo và cho phép cấp lại mật khẩu, tránh tạo hồ sơ trùng.

### Chi tiết và trạng thái

- Chi tiết hiển thị đầy đủ hồ sơ, trạng thái enabled và locked, ngày tạo/cập nhật tài khoản.
- “Ngừng hoạt động” đặt enabled=false; “Kích hoạt” đặt enabled=true. Không tự xóa locked khi kích hoạt; nếu cần mở khóa, thực hiện bằng thao tác riêng có xác nhận.
- Xác nhận trước khi ngừng hoạt động hoặc đặt lại mật khẩu; không xóa cứng hồ sơ lễ tân.
- Đặt lại mật khẩu sinh mật khẩu tạm mới và yêu cầu đổi; thu hồi refresh token và kiểm tra hiệu lực phiên/JWT cũ.
- JWT filter hiện kiểm tra enabled/locked mỗi request. Cần kiểm chứng và bổ sung kiểm tra trạng thái cho Web session để tài khoản bị ngừng không tiếp tục thao tác qua phiên đã đăng nhập.
- Kiểm tra luồng đổi mật khẩu trên cổng staff: cờ mustChangePassword phải được thực thi, không chỉ hiển thị.

## 3. Thiết kế kỹ thuật đề xuất

### Backend và dữ liệu

- Giữ mô hình user_accounts → staff → receptionists; MVP không cần bảng nhân sự mới.
- Bổ sung ReceptionistDtos, ReceptionistService, ReceptionistController trong module staff.
- Bổ sung truy vấn tìm kiếm/phân trang và lấy account hiệu quả, tránh truy vấn N+1.
- Bổ sung kiểm tra mã nhân viên có loại trừ ID hiện tại trong StaffRepository.
- Tách DTO đầu vào/đầu ra; không trả entity hoặc passwordHash.
- Lỗi theo quy ước API hiện có: 400 dữ liệu sai, 403 không đủ quyền, 404 hồ sơ không tồn tại, 409 dữ liệu trùng.
- Các endpoint đều chỉ cho ADMIN; kiểm tra quyền ở server cho cả đọc và ghi.

### API đề xuất

- GET /api/v1/receptionists?query=&accountStatus=&shift=&page=0&size=15 — danh sách phân trang.
- GET /api/v1/receptionists/{id} — chi tiết.
- POST /api/v1/receptionists — tạo hồ sơ và tài khoản.
- PUT /api/v1/receptionists/{id} — cập nhật hồ sơ.
- PATCH /api/v1/receptionists/{id}/active-status — thay đổi enabled.
- POST /api/v1/receptionists/{id}/reset-password — cấp mật khẩu tạm mới.

ID trong các đường dẫn là Receptionist ID, không phải account ID. Đây là hợp đồng đề xuất, chưa tồn tại trong ứng dụng.

### Web Admin

- ReceptionistManagementController tại /admin/receptionists.
- Form và client chuyên biệt trong api.admin.receptionist; giữ cách Web Admin gọi REST API qua RestClient như các màn hiện có.
- Template receptionists/list.html, form.html, detail.html, tái sử dụng layout/CSS chung.
- GET danh sách, /new, /{id}, /{id}/edit; các thay đổi dùng POST từ form web và chuyển tiếp sang API tương ứng.
- Giữ CSRF cho form; lưu thành công redirect với thông báo; lỗi validation giữ dữ liệu form và báo tại trường.
- Lễ tân không được truy cập màn quản lý tài khoản lễ tân hoặc các API tương ứng.

## 4. Thứ tự triển khai

1. Chốt dữ liệu và quy tắc: bộ ca làm, trạng thái, chuẩn điện thoại; kiểm tra dữ liệu lễ tân hiện có, luồng đổi mật khẩu và session.
2. Làm backend: DTO, repository, service, API; tạo/sửa nguyên tử, kiểm tra trùng xuyên loại nhân viên, phân quyền, vòng đời tài khoản và mật khẩu.
3. Làm Web Admin: danh sách/tìm kiếm/lọc/phân trang, form, chi tiết, sidebar, xác nhận và phản hồi lỗi.
4. Hoàn thiện cấp mật khẩu/email, kiểm tra vô hiệu hóa phiên, dữ liệu demo và tài liệu API; chạy kiểm thử nghiệp vụ và quyền.

Mỗi bước có thể triển khai thành một phần thay đổi review riêng; bước 3 phụ thuộc hợp đồng API ở bước 2. Chưa ước lượng ngày công vì chưa chốt phạm vi phân ca và xử lý phiên hiện có.

## 5. Tiêu chí nghiệm thu

- Admin tạo lễ tân và đăng nhập được bằng tài khoản đó trên /staff; phải đổi mật khẩu tạm trước thao tác nghiệp vụ.
- Từ chối điện thoại/email trùng với bất kỳ vai trò nào; từ chối mã trùng với nhân viên khác; cập nhật giữ nguyên giá trị của chính hồ sơ vẫn thành công.
- Tạo lỗi không để lại tài khoản hoặc hồ sơ mồ côi; gửi mail lỗi không làm người dùng tưởng tài khoản chưa được tạo.
- Danh sách tìm kiếm/lọc kết hợp và phân trang đúng; sửa dữ liệu cập nhật cả account lẫn hồ sơ.
- Người không có ADMIN bị từ chối cả URL web và API, kể cả gửi request trực tiếp.
- Tài khoản ngừng hoạt động không đăng nhập mới hoặc tiếp tục thao tác bằng session/JWT cũ; kích hoạt không tự mở khóa.
- Đặt lại mật khẩu vô hiệu hóa thông tin xác thực cũ theo chính sách đã chốt và buộc đổi mật khẩu mới.
- Lịch sử check-in vẫn giữ liên kết với lễ tân sau khi tài khoản ngừng hoạt động.
- Kiểm thử tập trung vào transaction, dữ liệu trùng, quyền, trạng thái và mật khẩu; chạy bộ kiểm thử backend hiện có bằng .\mvnw.cmd -B -pl backend/gym-api test khi triển khai.

## 6. Mở rộng sau MVP

- Phân ca theo ngày/tuần, phát hiện trùng ca và quản lý nghỉ phép: cần bảng ShiftAssignment riêng; trường shift hiện tại chỉ là ca mặc định, không phải lịch làm việc.
- Nhật ký admin tạo/sửa/ngừng/cấp lại mật khẩu với người thực hiện và thời điểm, không lưu mật khẩu.
- Thống kê thao tác quầy theo lễ tân, ưu tiên lịch sử check-in đã có; các chỉ số thu tiền cần kiểm tra nguồn dữ liệu nghiệp vụ trước.
- Ảnh đại diện, xuất danh sách; chấm công, lương và quản lý nhiều chi nhánh chỉ thêm khi có yêu cầu.
