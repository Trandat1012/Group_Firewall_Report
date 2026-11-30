# PulseFit Gym Management System

PulseFit là hệ thống quản lý phòng gym gồm một ứng dụng Flutter cho hội viên/PT và một ứng dụng Spring Boot duy nhất cung cấp API, Web Admin Thymeleaf và kết nối MySQL.

## Thành phần đang sử dụng

```text
mobile-app/                 Flutter App cho Member và PT
backend/gym-api/            REST API + Web Admin + nghiệp vụ + truy cập MySQL
docs/                       Tài liệu kiến trúc/API/database
```

Web Admin không phải một service riêng. Giao diện, controller và tài nguyên của Web Admin nằm trong `backend/gym-api/src/main/resources/templates`, `static` và package `api.admin`.

## Chức năng chính

- Xác thực JWT cho Mobile/API và session cho Web Admin.
- Phân quyền `ADMIN`, `RECEPTIONIST`, `TRAINER`, `MEMBER`.
- Admin quản lý hội viên, gói tập và tài khoản PT.
- Admin quản lý lễ tân tại `/admin/receptionists`: thêm/sửa hồ sơ, tìm kiếm/lọc/phân trang, kích hoạt/ngừng hoạt động và cấp lại mật khẩu. Lễ tân phải đổi mật khẩu tạm trên cổng staff trước khi thao tác.
- Member xem PT/lịch khả dụng, đặt/hủy lịch, xem lịch hẹn và đánh giá sau buổi tập.
- PT quản lý lịch khả dụng, xử lý yêu cầu, hủy/hoàn thành buổi tập và xem thông báo.
- Trừ lượt PT khi hoàn thành, giữ slot khi đặt và kiểm soát xung đột lịch.
- Thông báo trong ứng dụng cho các thay đổi liên quan đến lịch tập.

## Clone và chạy lần đầu

Yêu cầu: Git, JDK 21 và quyền truy cập một MySQL 8-compatible (MySQL local hoặc Aiven). Clone nhánh `develop`:

```powershell
git clone --branch develop https://github.com/NgQuVi/gym-management-system.git
cd gym-management-system
```

Tạo file cấu hình cá nhân từ file mẫu:

```powershell
Copy-Item .env.example .env
```

Điền `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD` và `GYM_DB_NAME` trong `.env` bằng thông tin ở trang **Aiven > MySQL service > Connection information**. Với Aiven, giữ `MYSQL_SSL_MODE=REQUIRED`. Ứng dụng tự nạp file này khi chạy từ thư mục gốc hoặc từ `backend/gym-api`.

`JWT_SECRET` trong file mẫu là khóa development công khai để mọi người clone về có thể chạy ngay. Không dùng khóa này khi deploy production; production phải ghi đè bằng `AUTH_JWT_SECRET` riêng.

Sau đó chạy backend từ thư mục gốc:

```powershell
.\mvnw.cmd -pl backend/gym-api spring-boot:run
```

Khi log có dòng `Started GymApiApplication`, kiểm tra `http://localhost:8080/actuator/health`; kết quả hợp lệ là `{"status":"UP"}`.

Web Admin và REST API dùng chung backend:

| Thành phần | Địa chỉ |
|---|---|
| Web Admin | http://localhost:8080/login |
| REST API | http://localhost:8080/api/v1 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Health check | http://localhost:8080/actuator/health |

Ứng dụng Flutter:

```powershell
cd mobile-app
flutter pub get
flutter run
```

API mặc định là `http://10.0.2.2:8080` trên Android Emulator và `http://localhost:8080` trên Web/desktop. Có thể thay đổi khi chạy:

```powershell
flutter run --dart-define=API_BASE_URL=http://192.168.1.10:8080
```

## Tài khoản demo

Seeder chỉ chạy với profile `local`/`dev` khi `AUTH_DEMO_SEED_ENABLED=true`.

| Vai trò | Tài khoản | Mật khẩu |
|---|---|---|
| Member | `0900000001` | `Temp@12345` |
| PT | `0900000002` | `Temp@12345` |
| Lễ tân | `0900000003` | `Temp@12345` |
| Admin | `admin` | `admin` |

Chỉ dùng các tài khoản trên cho phát triển và kiểm thử.

## Build và kiểm tra

```powershell
.\mvnw.cmd -B -pl backend/gym-api test

cd mobile-app
flutter analyze
flutter test
```

## Cấu hình và bảo mật

- Chỉ commit `.env.example`; không commit `.env` hoặc thông tin kết nối MySQL/Aiven lên Git.
- Có thể dùng các biến chuẩn `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` để ghi đè cấu hình `.env` trong CI/production.
- `application-local-secrets.yml` cũ không còn được nạp; chuyển các giá trị của file đó sang `.env`.
- Tắt demo seeder, thay toàn bộ mật khẩu mặc định và cấu hình JWT/SMTP riêng trước khi triển khai thật.
- Dùng `MAIL_DELIVERY=console` nếu không cần gửi email SMTP thật.
- Với lễ tân mới, cấu hình `MAIL_DELIVERY=smtp` và các biến `SPRING_MAIL_*` để nhận mật khẩu tạm qua email. Chế độ console không gửi hoặc in mật khẩu; màn chi tiết báo rõ và cho phép cấp lại sau khi cấu hình SMTP. Xem [hướng dẫn quản lý lễ tân](docs/api/receptionist-management.md).
