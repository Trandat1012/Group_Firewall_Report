# BẢNG CHECKLIST & KẾ HOẠCH DEMO ĐỊNH KỲ HỆ THỐNG QUẢN LÝ PHÒNG GYM (PULSEFIT)
> **Tài liệu phục vụ Báo cáo & Demo định kỳ 2 tuần/lần vào Thứ Ba với Giảng viên Hướng dẫn**  
> *Mốc thời gian:* Từ 03/11/2026 đến 25/12/2026 (Chu kỳ 2 tuần / lần)  
> *Hệ thống:* PulseFit Gym Management System  
> *Nền tảng:* Web Admin & Staff Console (Spring Boot + Thymeleaf) & Mobile App (Flutter)

---

## MỤC LỤC
1. [Kế hoạch & Chuẩn bị trước buổi Demo (Pre-Demo Setup)](#1-kế-hoạch--chuẩn-bị-trước-buổi-demo-pre-demo-setup)
2. [Checklist chi tiết chức năng theo 4 Role](#2-checklist-chi-tiết-chức-năng-theo-4-role)
   - [Role 1: Nhân viên Lễ tân (Receptionist)](#role-1-nhân-viên-lễ-tân-receptionist---web-staff-portal-staff)
   - [Role 2: Hội viên (Member)](#role-2-hội-viên-member---mobile-app-flutter)
   - [Role 3: Huấn luyện viên cá nhân (Personal Trainer - PT)](#role-3-huấn-luyện-viên-cá-nhân-pt---mobile-app-flutter)
   - [Role 4: Quản trị viên hệ thống (Admin)](#role-4-quản-trị-viên-hệ-thống-admin---web-admin-portal-admin)
3. [Kế hoạch Demo chi tiết từng đợt (Sprint Demo Plan từ 03/11 đến 25/12/2026)](#3-kế-hoạch-demo-chi-tiết-từng-đợt-sprint-demo-plan-từ-0311-đến-25122026)
   - [Đợt 1 (Đã hoàn thành - Thứ Ba, 03/11/2026)](#đợt-1-đã-hoàn-thành---thứ-ba-03112026)
   - [Đợt 2 (Thứ Ba, 17/11/2026): Phân hệ Đặt lịch Huấn luyện viên (Member ↔ PT)](#đợt-2-thứ-ba-17112026-phân-hệ-đặt-lịch-huấn-luyện-viên-member--pt)
   - [Đợt 3 (Thứ Ba, 01/12/2026): Hoàn thành ca dạy, Giáo án, InBody & Quy trình Bảo lưu gói](#đợt-3-thứ-ba-01122026-hoàn-thành-ca-dạy-giáo-án-inbody--quy-trình-bảo-lưu-gói)
   - [Đợt 4 (Thứ Ba, 15/12/2026): Trợ lý AI Chatbot tư vấn thông minh & Quản trị gói tập](#đợt-4-thứ-ba-15122026-trợ-lý-ai-chatbot-tư-vấn-thông-minh--quản-trị-gói-tập)
   - [Đợt 5 (Thứ Ba, 22/12/2026): Dashboard Quản trị, Báo cáo Doanh thu & Tổng kết Nghiệm thu](#đợt-5-thứ-ba-22122026-dashboard-quản-trị-báo-cáo-doanh-thu--tổng-kết-nghiệm-thu)

---

## 1. KẾ HOẠCH & CHUẨN BỊ TRƯỚC BUỔI DEMO (PRE-DEMO SETUP)

### 1.1. Môi trường & Thiết bị khởi chạy
- [ ] **Backend API:** Khởi động Spring Boot service `gym-api` (Port `8080`), kết nối cơ sở dữ liệu MySQL hoạt động trơn tru.
- [ ] **Web Browser:** Mở sẵn 2 trình duyệt riêng biệt (hoặc 1 cửa sổ thường + 1 cửa sổ Incognito/Ẩn danh) để không bị đè Session:
  - Cửa sổ 1: Đăng nhập quyền **ADMIN** (`http://localhost:8080/admin`).
  - Cửa sổ 2: Đăng nhập quyền **RECEPTIONIST** (`http://localhost:8080/staff`).
- [ ] **Mobile App (Flutter):**
  - Chạy sẵn máy ảo Android Emulator hoặc kết nối thiết bị thật qua cáp/Wi-Fi (`flutter run`).
  - Chuẩn bị sẵn 2 tài khoản trên điện thoại: 1 tài khoản **MEMBER** và 1 tài khoản **PT (Trainer)**.
- [ ] **Máy chiếu / Chia sẻ màn hình:** Đặt layout màn hình trực quan (Bên trái: Web Browser, Bên phải: Flutter App / Màn hình điện thoại).

### 1.2. Danh sách Tài khoản Demo mẫu (Credentials)
| Vai trò (Role) | Cổng đăng nhập | Tài khoản mẫu (Phone / Email) | Mật khẩu | Ghi chú trạng thái dữ liệu |
| :--- | :--- | :--- | :--- | :--- |
| **Admin** | Web `/login` $\rightarrow$ `/admin` | `admin@pulsefit.vn` / `0900000001` | `Admin@123` | Toàn quyền quản trị hệ thống |
| **Receptionist** | Web `/login` $\rightarrow$ `/staff` | `letan01@pulsefit.vn` / `0900000002` | `Staff@123` | Ca trực lễ tân quầy |
| **Trainer (PT)** | Mobile App | `trainer01@pulsefit.vn` / `0900000003` | `Trainer@123` | PT Yoga/Gym có lịch trống |
| **Member 1 (Active)** | Mobile App | `member01@pulsefit.vn` / `0900000004` | `Member@123` | Đang có gói tập VIP, còn hạn |
| **Member 2 (Hết hạn/Mới)**| Mobile App / Web | `member02@pulsefit.vn` / `0900000005` | `Member@123` | Chưa có gói tập (để demo mua gói) |

---

## 2. CHECKLIST CHI TIẾT CHỨC NĂNG THEO 4 ROLE

---

### ROLE 1: NHÂN VIÊN LỄ TÂN (RECEPTIONIST) - Web Staff Portal (`/staff`)
*Lễ tân chịu trách nhiệm vận hành tại quầy: check-in ra vào, tiếp đón khách, đăng ký hội viên mới, gia hạn gói tập và xử lý các sự cố check-in thủ công.*

- [X] **1. Xác thực & Đổi mật khẩu bắt buộc:**
  - [X] Đăng nhập thành công tại `/login` với tài khoản Lễ tân được cấp.
  - [X] Hệ thống tự động chuyển hướng vào `/staff` (thay vì `/admin`).
  - [X] Nếu là tài khoản vừa được tạo mật khẩu tạm, hệ thống bắt buộc chuyển sang `/staff/change-password` và khóa các tác vụ khác cho đến khi đổi mật khẩu mới.
- [X] **2. Trang Tổng quan ca trực (Dashboard `/staff`):**
  - [X] Xem thống kê số lượng hội viên đang có mặt trong phòng tập theo thời gian thực (Live Occupancy).
  - [X] Xem tổng số lượt check-in trong ngày hôm nay.
  - [X] Giao diện sidebar chỉ hiển thị các chức năng cho phép của Lễ tân, ẩn các menu Admin (không thấy Quản lý PT, Báo cáo doanh thu, Quản lý tài khoản Lễ tân).
- [X] **3. Quét mã QR ra vào cổng (Access Scan `/staff/access-scan`):**
  - [X] Giao diện quét mã QR phản hồi tức thì với token mã hóa từ Mobile App của Hội viên.
  - [X] **Trường hợp hợp lệ:** Quét mã của Member có gói ACTIVE $\rightarrow$ Hiển thị popup xanh "HỢP LỆ (ACCESS GRANTED)", hiển thị họ tên hội viên, loại gói, hạn dùng, trạng thái "Mở cổng / Cho phép vào".
  - [ ] **Trường hợp không hợp lệ:**
    - [ ] Gói tập đã hết hạn $\rightarrow$ Báo lỗi đỏ "Gói tập hết hạn".
    - [ ] Tài khoản đang trong thời gian bảo lưu (FROZEN) $\rightarrow$ Báo lỗi "Tài khoản đang bảo lưu".
    - [ ] Mã QR hết hạn (sau 30s) $\rightarrow$ Báo lỗi "Mã QR đã hết hạn, vui lòng làm mới trên app".
- [X] **4. Giám sát vận hành & Check-in thủ công (`/staff/operations`):**
  - [X] Xem bảng dữ liệu Check-in Live Feed cập nhật lượt ra/vào mới nhất (Thời gian, Họ tên, Cổng vào, Kết quả hợp lệ/từ chối).
  - [X] Lọc lịch sử check-in theo ngày, theo cổng (Cổng chính, Cổng VIP) và theo trạng thái.
  - [X] Thực hiện **Check-in thủ công (Manual Check-in)** bằng SĐT hoặc Mã hội viên khi khách quên điện thoại / điện thoại hết pin.
- [X] **5. Quản lý Hội viên tại quầy (`/staff/members`):**
  - [X] Tìm kiếm nhanh hội viên theo Tên, SĐT, Email hoặc Mã hội viên.
  - [X] Thêm mới hồ sơ hội viên tại quầy: Nhập Họ tên, Ngày sinh, Giới tính, SĐT, Email, Địa chỉ.
  - [X] Xem chi tiết hồ sơ: Xem thông tin cá nhân, gói tập hiện tại, lịch sử giao dịch.
  - [X] Đăng ký mua gói tập hoặc gia hạn gói tập trực tiếp tại quầy cho khách hàng.
- [X] **6. Tra cứu Gói tập (`/staff/packages`):**
  - [X] Xem danh sách các gói tập đang mở bán (Giá, Thời hạn ngày/tháng, Quyền lợi, Số buổi PT đi kèm) để tư vấn cho khách.

---

### ROLE 2: HỘI VIÊN (MEMBER) - Mobile App (Flutter)
*Hội viên trải nghiệm ứng dụng di động: vào cổng bằng QR, mua gói tập, đặt lịch PT, gửi yêu cầu bảo lưu, theo dõi sức khỏe, chat với AI và đánh giá chất lượng buổi tập.*

- [X] **1. Đăng nhập & Trang chủ cá nhân (Home Dashboard):**
  - [X] Đăng nhập thành công trên ứng dụng Flutter với SĐT/Email và Mật khẩu.
  - [X] Dashboard hiển thị lời chào cá nhân hóa, huy hiệu trạng thái gói tập (`ACTIVE`, `EXPIRED`, `FROZEN`).
  - [X] Đếm số lượng thông báo chưa đọc trên góc chuông thông báo.
  - [ ] Hiển thị Card tóm tắt buổi tập PT sắp tới (Thời gian, Tên PT, Bộ môn).
- [X] **2. Thẻ vào cổng điện tử (Check-in QR Code):**
  - [X] Nút nổi Floating Action Button **"Mã vào cổng"** chỉ xuất hiện khi Member có gói tập `ACTIVE`.
  - [X] Mở hộp thoại mã QR cá nhân hóa với hiệu ứng countdown 30 giây (xoay vòng bảo mật chống chụp màn hình chia sẻ cho người khác).
  - [X] Thử nhấn làm mới mã QR hoặc chờ hết 30s để mã tự sinh token mới.
- [X] **3. Khám phá & Đăng ký Gói tập (Membership Packages):**
  - [X] Mở danh mục "Gói tập" xem danh sách các gói: Standard, Premium, VIP, Gói PT.
  - [X] Xem chi tiết gói: Giá niêm yết, thời hạn sử dụng, tiện ích kèm theo (khăn, nước uống, tủ đồ cá nhân, số buổi PT).
  - [X] Thao tác mua gói / gia hạn gói tập qua cổng thanh toán giả lập hoặc VNPay.
- [ ] **4. Đặt lịch Huấn luyện viên cá nhân (PT Booking):**
  - [ ] **Xem danh sách PT:** Xem danh sách huấn luyện viên, xem ảnh, số năm kinh nghiệm, chuyên môn (Tăng cơ, Giảm mỡ, Yoga, Boxing) và điểm đánh giá sao trung bình.
  - [ ] **Xem chi tiết PT & Lịch trống:** Bấm vào hồ sơ PT để xem các khung giờ khả dụng trong tuần của PT đó.
  - [ ] **Gửi yêu cầu đặt lịch:** Chọn ngày, chọn khung giờ trống, nhập mục tiêu buổi tập $\rightarrow$ Gửi yêu cầu đặt lịch.
  - [ ] **Quản lý lịch hẹn:**
    - [ ] Tab "Đang chờ" (Pending): Xem yêu cầu vừa gửi đang chờ PT phản hồi.
    - [ ] Tab "Đã xác nhận" (Confirmed): Xem các ca tập đã được PT đồng ý.
    - [ ] Tab "Lịch sử" (Completed / Cancelled): Xem các buổi tập đã qua.
  - [ ] **Hủy lịch hẹn:** Thao tác hủy lịch hẹn kèm lý do hủy (kiểm tra điều kiện hủy trước ca tập).
  - [ ] **Đánh giá & Nhận xét PT (Rating & Review):** Sau khi buổi tập hoàn thành, xuất hiện popup hoặc nút đánh giá 1-5 sao kèm nhận xét về thái độ và chuyên môn của PT.
- [ ] **5. Gửi Đơn xin Bảo lưu Gói tập (Membership Freeze / Hold Request):**
  - [ ] Vào mục "Bảo lưu" / "Yêu cầu bảo lưu".
  - [ ] Chọn khoảng thời gian: Ngày bắt đầu bảo lưu $\rightarrow$ Ngày kết thúc bảo lưu.
  - [ ] Nhập lý do (ví dụ: "Đi công tác xa", "Bị chấn thương cần nghỉ dưỡng").
  - [ ] Gửi đơn và theo dõi trạng thái đơn trên app:
    - [ ] Trạng thái `PENDING`: Đang chờ Admin duyệt.
    - [ ] Trạng thái `APPROVED`: Đã duyệt, hiển thị thông báo ngày hết hạn gói tập mới được cộng thêm.
    - [ ] Trạng thái `REJECTED`: Bị từ chối kèm lý do từ chối cụ thể từ Ban quản lý.
- [ ] **6. Theo dõi Sức khỏe & Chỉ số InBody (Body Metrics & Workout History):**
  - [ ] Xem thông số đo mới nhất: Cân nặng, Chiều cao, BMI, Tỷ lệ mỡ (% Body Fat), Khối lượng cơ bắp (Muscle Mass).
  - [ ] Xem biểu đồ / danh sách lịch sử đo InBody theo từng giai đoạn đo.
  - [ ] Xem lịch sử buổi tập (Workout History): Xem danh sách các bài tập, số set, số rep và ghi chú dặn dò do PT nhập cho mình sau mỗi buổi.
- [ ] **7. Trung tâm Thông báo (Notifications):**
  - [ ] Nhận thông báo tức thì khi PT chấp nhận/từ chối lịch hẹn.
  - [ ] Nhận thông báo khi Admin phê duyệt/từ chối đơn bảo lưu.
  - [ ] Nhận thông báo nhắc nhở trước giờ tập.
- [ ] **8. Trợ lý AI & Chatbot Tư vấn Dịch vụ (Google Gemini Gen AI):**
  - [ ] Giao diện Trò chuyện với Trợ lý AI trên Mobile App (`ChatPage`).
  - [ ] Tư vấn gói tập động (Dynamic Context): Truy vấn dữ liệu trực tiếp từ Database các gói `ACTIVE` để trả lời chính xác giá tiền, thời hạn, quyền lợi và số buổi PT.
  - [ ] Cá nhân hóa câu trả lời dựa trên gói tập và trạng thái tài khoản của hội viên đang đăng nhập.
  - [ ] Hướng dẫn sử dụng app, tra cứu quy định và nội quy phòng tập.
  - [ ] Thiết lập Guardrails (Rào chắn phạm vi): Kiên quyết từ chối lịch sự mọi câu hỏi ngoài lề phòng gym, chống Prompt Injection / Jailbreak.
  - [ ] Gợi ý câu hỏi nhanh (Quick Prompts) thích ứng linh hoạt theo ngữ cảnh màn hình hiện tại.

---

### ROLE 3: HUẤN LUYỆN VIÊN CÁ NHÂN (PT) - Mobile App (Flutter)
*PT quản lý ca dạy, duyệt lịch hẹn của học viên, theo dõi tiến độ thể chất và nhập giáo án tập luyện sau mỗi buổi tập.*

- [ ] **1. Đăng nhập & Giao diện Dashboard Huấn luyện viên:**
  - [ ] Đăng nhập tài khoản PT trên Mobile App. Giao diện tự động tối ưu cho vai trò PT.
  - [ ] Card tổng quan: Số lượng ca dạy hôm nay, số yêu cầu đặt lịch mới đang chờ duyệt.
  - [ ] Nút tiện ích nhanh: "Khả dụng", "Yêu cầu", "Lịch dạy", "Đo Body".
- [ ] **2. Thiết lập Khung giờ Khả dụng (Trainer Availability):**
  - [ ] PT mở màn hình "Khả dụng" để cài đặt thời gian làm việc.
  - [ ] Bật/tắt các khung giờ rảnh theo các ngày trong tuần (Thứ 2 đến Chủ nhật, các slot 1 tiếng).
  - [ ] Lưu cấu hình khung giờ khả dụng để Member có thể thấy và đặt lịch.
- [ ] **3. Tiếp nhận & Xử lý Yêu cầu Đặt lịch (Trainer Bookings):**
  - [ ] Nhận thông báo khi có Member gửi yêu cầu đặt lịch mới.
  - [ ] Mở tab "Yêu cầu chờ duyệt" (Pending Requests): Xem tên học viên, SĐT, mục tiêu tập luyện, ngày giờ đề xuất.
  - [ ] **Hành động Chấp nhận (Accept):** Bấm xác nhận ca dạy $\rightarrow$ Buổi tập chuyển sang trạng thái `CONFIRMED`, tự động khóa khung giờ đó không cho học viên khác đặt trùng, gửi thông báo cho Member.
  - [ ] **Hành động Từ chối (Reject):** Bấm từ chối kèm ghi chú lý do bận $\rightarrow$ Buổi tập chuyển `REJECTED`, giải phóng slot, gửi thông báo phản hồi cho Member.
- [ ] **4. Quản lý Lịch dạy & Xác nhận Hoàn thành buổi tập:**
  - [ ] Xem danh sách ca dạy đã xác nhận (Confirmed) theo ngày/tuần.
  - [ ] Chi tiết buổi tập: Bấm vào ca tập để xem thông tin học viên, tình trạng thể lực.
  - [ ] **Xác nhận hoàn thành ca tập:** Khi kết thúc buổi dạy, PT bấm "Hoàn thành buổi tập" $\rightarrow$ Hệ thống cập nhật trạng thái `COMPLETED` để trừ số buổi của gói và kích hoạt quyền đánh giá cho Member.
- [ ] **5. Nhập Giáo án & Bài tập cho Học viên (Workout Editor):**
  - [ ] Trong hoặc sau buổi tập, PT mở "Ghi nhận bài tập" cho học viên.
  - [ ] Thêm các bài tập đã thực hiện (Ví dụ: Barbell Squat, Bench Press, Dumbbell Lunges,...).
  - [ ] Nhập số Set, số Reps, mức tạ (kg) và ghi chú dặn dò về dinh dưỡng/nghỉ ngơi.
  - [ ] Lưu giáo án $\rightarrow$ Dữ liệu ngay lập tức hiển thị trên mục "Lịch sử tập" của tài khoản Member.
- [ ] **6. Đo & Cập nhật Chỉ số InBody cho Học viên (Trainer Measurement):**
  - [ ] PT mở tính năng "Đo Body".
  - [ ] Chọn học viên từ danh sách học viên của mình.
  - [ ] Nhập các chỉ số đo thực tế từ máy đo InBody: Chiều cao, Cân nặng, % Mỡ, Khối lượng cơ xương, Tỷ lệ mỡ nội tạng.
  - [ ] Bấm "Lưu kết quả đo" $\rightarrow$ Dữ liệu tự động đồng bộ vào biểu đồ sức khỏe của học viên.
- [ ] **7. Mã QR Ra/Vào cá nhân của PT (Trainer QR):**
  - [ ] PT mở tab "QR ra vào" để tạo mã QR mở cổng đến làm việc.
  - [ ] Quét mã tại quầy lễ tân để ghi nhận ca làm việc thực tế.

---

### ROLE 4: QUẢN TRỊ VIÊN HỆ THỐNG (ADMIN) - Web Admin Portal (`/admin`)
*Admin nắm giữ quyền hạn cao nhất: theo dõi doanh thu toàn diện, quản lý tài khoản nhân sự (PT, Lễ tân), quản lý gói tập, duyệt bảo lưu và kiểm soát đánh giá chất lượng dịch vụ.*

- [ ] **1. Dashboard Quản trị Cấp cao (`/admin`):**
  - [ ] Xem chỉ số thống kê thời gian thực: Tổng doanh thu tháng, số hội viên mới gia nhập, số lượt check-in hôm nay, số ca PT đã hoàn thành.
  - [ ] Xem biểu đồ phân bổ hội viên theo từng loại gói tập.
  - [ ] Menu điều hướng đầy đủ tất cả các phân hệ quản lý hệ thống.
- [ ] **2. Báo cáo Thống kê & Doanh thu (`/admin/reports/revenue`):**
  - [ ] Xem biểu đồ doanh thu theo Ngày, Tháng, Năm.
  - [ ] Lọc doanh thu theo hình thức thanh toán (Tiền mặt tại quầy, Chuyển khoản, VNPay).
  - [ ] Xem bảng xếp hạng các gói tập bán chạy nhất đem lại doanh thu cao.
  - [ ] Xuất báo cáo thống kê hoặc xem tóm tắt chỉ số tài chính phục vụ đánh giá hiệu quả kinh doanh.
- [X] **3. Quản lý Nhân sự Lễ tân (`/admin/receptionists`):**
  - [X] Xem danh sách nhân viên lễ tân (Mã nhân viên, Họ tên, SĐT, Email, Ngày vào làm, Trạng thái tài khoản `ACTIVE`/`INACTIVE`/`LOCKED`).
  - [X] **Thêm mới Lễ tân:** Nhập thông tin hồ sơ $\rightarrow$ Hệ thống tự sinh mã nhân viên và mật khẩu tạm, gửi email thông báo.
  - [X] **Cấp lại mật khẩu (Reset Password):** Khi lễ tân quên mật khẩu hoặc lỗi mail, Admin ấn cấp lại mật khẩu tạm trực tiếp.
  - [X] **Khóa / Kích hoạt tài khoản:** Tắt kích hoạt khi nhân viên nghỉ việc $\rightarrow$ Ngay lập tức thu hồi mọi session đăng nhập của lễ tân đó.
- [X] **4. Quản lý Đội ngũ Huấn luyện viên - PT (`/admin/trainers`):**
  - [X] Xem danh sách PT, hình ảnh, chuyên môn, xếp hạng sao trung bình và số lượng học viên đang phụ trách.
  - [X] **Thêm mới PT:** Tạo hồ sơ huấn luyện viên mới, upload ảnh đại diện, chọn chuyên môn (Gym, Yoga, Pilates, Boxing), kinh nghiệm công tác.
  - [X] **Chỉnh sửa / Cập nhật:** Sửa thông tin hồ sơ, thay đổi trạng thái hoạt động (Active/Inactive).
  - [X] **Cấp lại mật khẩu cho PT.**
- [ ] **5. Quản lý Gói tập Gym (`/admin/packages`):**
  - [ ] Xem danh sách các gói tập hiện có trong hệ thống (Standard 1 tháng, 3 tháng, VIP 1 năm, Gói kèm PT,...).
  - [ ] **Tạo mới gói tập:** Nhập Tên gói, Đơn giá, Thời hạn (Số ngày), Số buổi PT kèm theo, Mô tả chi tiết quyền lợi.
  - [ ] **Chỉnh sửa gói tập:** Thay đổi giá bán, cập nhật mô tả khuyến mãi.
  - [ ] **Bật/Tắt gói:** Chuyển trạng thái gói sang ẩn (Inactive) để ngừng bán trên App và Web mà không làm mất lịch sử hội viên cũ.
- [ ] **6. Phê duyệt Đơn xin Bảo lưu Gói tập (`/admin/hold-requests`):**
  - [ ] Xem danh sách đơn xin bảo lưu từ hội viên với trạng thái `PENDING`.
  - [ ] Xem chi tiết đơn: Tên hội viên, Gói tập hiện tại, Ngày bắt đầu bảo lưu, Ngày kết thúc bảo lưu, Số ngày bảo lưu, Lý do xin bảo lưu.
  - [ ] **Trường hợp Phê duyệt (Approve):**
    - [ ] Nhấn "Phê duyệt" đơn.
    - [ ] Hệ thống tự động chuyển trạng thái Member sang "Bảo lưu" (`FROZEN`).
    - [ ] Hệ thống **tự động tính toán lại thời hạn gói tập**: Gia hạn ngày hết hạn (`expirationDate`) của Member tịnh tiến tương ứng số ngày bảo lưu.
    - [ ] Gửi thông báo phê duyệt kèm ngày hết hạn mới đến điện thoại Member.
  - [ ] **Trường hợp Từ chối (Reject):**
    - [ ] Nhấn "Từ chối" $\rightarrow$ Nhập lý do từ chối (Ví dụ: "Đã vượt quá số ngày bảo lưu tối đa của gói", "Đơn nộp sát ngày không hợp lệ").
    - [ ] Trạng thái gói tập Member giữ nguyên, gửi thông báo từ chối kèm lý do cho Member.
- [ ] **7. Giám sát Lịch dạy & Lịch sử Buổi tập (`/admin/schedule` & `/admin/operations/training-history`):**
  - [ ] Xem lịch biểu tổng thể (Master Schedule) của toàn bộ phòng tập: Xem PT nào đang dạy ai vào khung giờ nào.
  - [ ] Tra cứu lịch sử buổi tập: Lọc theo PT, theo trạng thái (`COMPLETED`, `CANCELLED`, `NO_SHOW`), theo khoảng thời gian từ ngày... đến ngày...
- [ ] **8. Quản lý Đánh giá & Phản hồi PT (`/admin/trainer-reviews`):**
  - [ ] Xem toàn bộ danh sách đánh giá của Hội viên gửi lên sau các buổi tập PT.
  - [ ] Xem số sao đánh giá (1 đến 5 sao), nội dung nhận xét chi tiết, thời gian gửi và người gửi.
  - [ ] Lọc theo Huấn luyện viên hoặc theo mức sao (1-2 sao để kiểm tra khiếu nại, 5 sao để khen thưởng).
- [X] **9. Quản lý Hội viên Toàn diện (`/admin/members`):**
  - [X] Tìm kiếm, xem chi tiết toàn bộ hồ sơ hội viên trong hệ thống.
  - [X] Xem lịch sử mua gói, lịch sử check-in vào cửa và chỉ số đo InBody của hội viên.
  - [X] Phân quyền hoặc khóa tài khoản vi phạm nội quy phòng tập.

---

## 3. KẾ HOẠCH DEMO CHI TIẾT TỪNG ĐỢT (SPRINT DEMO PLAN TỪ 03/11 ĐẾN 25/12/2026)

Lịch demo cố định: **Thứ Ba định kỳ 2 tuần 1 lần**, chia làm 5 đợt cụ thể:

```
[03/11/2026] Đợt 1 (Đã hoàn thành) ──> [17/11/2026] Đợt 2: Đặt lịch PT (Member ↔ PT)
                                    ──> [01/12/2026] Đợt 3: Giáo án, InBody & Bảo lưu gói
                                    ──> [15/12/2026] Đợt 4: Chatbot AI & Quản trị gói tập
                                    ──> [22/12/2026] Đợt 5: Dashboard, Doanh thu & Nghiệm thu
```

---

### ĐỢT 1: ĐÃ HOÀN THÀNH - Thứ Ba, 03/11/2026
*Nội dung nhóm đã demo thành công:*
- **Lễ tân:** Đăng nhập & đổi mật khẩu; Dashboard ca trực; Quét QR hợp lệ mở cổng; Check-in thủ công tại quầy; Đăng ký & quản lý hồ sơ hội viên; Tra cứu gói tập.
- **Member:** Đăng nhập; Dashboard thông tin gói tập; Mã vào cổng QR xoay vòng 30s; Mua/gia hạn gói tập.
- **Admin:** Quản lý tài khoản Lễ tân (thêm mới, reset mật khẩu, khóa/kích hoạt); Quản lý PT (thêm hồ sơ, chuyên môn, cấp mật khẩu); Quản lý hồ sơ hội viên toàn diện.

---

### ĐỢT 2: Thứ Ba, 17/11/2026 — PHÂN HỆ ĐẶT LỊCH HUẤN LUYỆN VIÊN (MEMBER ↔ PT)
*Mục tiêu:* Trình diễn toàn bộ quy trình tương tác 2 chiều giữa Hội viên và Huấn luyện viên cá nhân trên Mobile App, kết hợp giám sát lịch tổng thể trên Web Admin.

#### 1. Các chức năng trình diễn:
- **Phía Huấn luyện viên (PT - Mobile App):**
  - **Đăng nhập PT & Giao diện Dashboard Huấn luyện viên:** Xem thống kê ca dạy hôm nay, số yêu cầu đặt lịch mới, thanh tiện ích nhanh.
  - **Thiết lập Khung giờ Khả dụng (Trainer Availability):** PT vào màn hình "Khả dụng", bật/tắt các slot giờ rảnh trong tuần (Thứ 2 đến Chủ nhật) để học viên có thể đặt.
  - **Mã QR ra vào của PT (Trainer QR):** Tạo mã QR cá nhân cho PT để quét ra vào phòng tập lúc bắt đầu ca làm.
- **Phía Hội viên (Member - Mobile App):**
  - **Xem danh sách & Hồ sơ PT (Member Trainers):** Tìm kiếm PT, xem chuyên môn, số năm kinh nghiệm, điểm đánh giá sao trung bình.
  - **Xem khung giờ rảnh & Đặt lịch hẹn (PT Booking):** Chọn PT, chọn ngày, chọn khung giờ trống do PT đã mở, nhập mục tiêu tập luyện $\rightarrow$ Bấm Gửi yêu cầu đặt lịch.
  - **Quản lý Lịch hẹn (Member Appointments):**
    - Mở tab "Đang chờ" (Pending): Xem yêu cầu vừa gửi đang chờ PT phản hồi.
    - Thao tác thử Hủy lịch hẹn (kèm lý do hủy) để xem trạng thái chuyển sang Cancelled.
- **Phía Huấn luyện viên (PT - Mobile App):**
  - **Tiếp nhận & Xử lý Yêu cầu (Trainer Bookings):** Nhận thông báo lịch mới, mở tab "Yêu cầu", xem thông tin học viên.
  - **Thao tác Chấp nhận (Accept):** Bấm xác nhận ca dạy $\rightarrow$ Lịch chuyển sang `CONFIRMED`, tự động khóa khung giờ đó trên lịch trống.
  - **Thao tác Từ chối (Reject):** Bấm từ chối một yêu cầu khác kèm ghi chú lý do bận $\rightarrow$ Slot được giải phóng.
  - **Xem Lịch dạy đã xác nhận:** Xem danh sách các ca dạy sắp tới theo ngày.
- **Phía Hội viên & Admin:**
  - **Member Mobile:** Nhận thông báo lịch đã được PT chấp nhận; Card "Lịch hẹn sắp tới" trên Home Dashboard hiển thị thông tin ca tập vừa chốt.
  - **Admin Web (`/admin/schedule`):** Xem Lịch biểu tổng thể (Master Schedule) hiển thị ca tập vừa đặt giữa Member và PT trên hệ thống.

#### 2. Điểm cần nói với Giảng viên:
- Giải thích cơ chế khóa slot tự động: Khi PT bấm Accept, hệ thống tự động khóa khung giờ đó để tránh xung đột lịch (Double Booking).
- Nhấn mạnh tính phân quyền di động: Cùng 1 app Flutter, đăng nhập tài khoản PT sẽ có giao diện làm việc riêng (Khả dụng, Yêu cầu, Lịch dạy), đăng nhập Member sẽ có giao diện đặt lịch riêng.

---

### ĐỢT 3: Thứ Ba, 01/12/2026 — HOÀN THÀNH CA DẠY, GIÁO ÁN, INBODY & QUY TRÌNH BẢO LƯU GÓI
*Mục tiêu:* Trình diễn các nghiệp vụ sau khi kết thúc buổi tập (soạn giáo án, cập nhật chỉ số thể hình, chấm điểm PT) và quy trình xử lý Đơn bảo lưu gói tập liên kết cả 3 vai trò (Member $\rightarrow$ Admin $\rightarrow$ Lễ tân).

#### 1. Các chức năng trình diễn:
- **Nghiệp vụ sau buổi tập PT (Mobile App):**
  - **PT Xác nhận Hoàn thành buổi tập:** PT mở ca dạy Confirmed, bấm "Hoàn thành buổi tập" $\rightarrow$ Cập nhật trạng thái `COMPLETED` và trừ 1 buổi tập trong gói của Member.
  - **PT Soạn Giáo án bài tập (Workout Editor):** Thêm bài tập (Squat, Bench Press,...), nhập số Set, số Reps, mức tạ (kg) và ghi chú dặn dò học viên.
  - **PT Nhập Chỉ số InBody cho Học viên (Trainer Measurement):** Chọn học viên, nhập số đo cân nặng, % mỡ, cơ bắp, mỡ nội tạng từ máy đo InBody.
  - **Member xem Lịch sử tập luyện (Workout History):** Học viên mở app xem ngay danh sách bài tập và dặn dò PT vừa nhập.
  - **Member xem Biểu đồ & Lịch sử InBody (Body Metrics):** Học viên kiểm tra các chỉ số sức khỏe vừa được cập nhật.
  - **Member Đánh giá PT (Rating & Review):** Bấm vào ca tập đã hoàn thành, chấm 5 sao và viết nhận xét về buổi tập.
  - **Admin Quản lý Đánh giá (`/admin/trainer-reviews`):** Admin vào web xem review 5 sao vừa được gửi, lọc theo PT để kiểm soát chất lượng đào tạo.
- **Quy trình Quản lý Bảo lưu Gói tập (Membership Hold Request):**
  - **Member Gửi Đơn bảo lưu trên Mobile:** Vào mục "Bảo lưu", chọn ngày bắt đầu $\rightarrow$ ngày kết thúc (ví dụ bảo lưu 7 ngày), nhập lý do xin nghỉ.
  - **Member theo dõi trạng thái đơn:** Đơn hiển thị ở trạng thái `PENDING`.
  - **Admin Xử lý Đơn bảo lưu trên Web (`/admin/hold-requests`):**
    - Mở danh sách đơn chờ duyệt, xem chi tiết lý do và thời gian xin bảo lưu của Member.
    - Bấm **"Phê duyệt" (Approve):** Hệ thống chuyển trạng thái Member sang `FROZEN`, tự động tính toán cộng thêm 7 ngày vào hạn sử dụng cũ của gói tập (`expirationDate`).
    - Demo thêm trường hợp **"Từ chối" (Reject):** Nhập lý do từ chối (ví dụ: đã vượt số ngày bảo lưu cho phép) $\rightarrow$ Thẻ giữ nguyên hạn.
  - **Member Nhận Thông báo Phê duyệt:** Mở app xem thông báo bảo lưu thành công kèm hạn sử dụng mới đã được kéo dài.
  - **Lễ tân kiểm tra chặn vào cổng (`/staff/access-scan`):** Lấy mã QR của Member đang bảo lưu quét tại quầy lễ tân $\rightarrow$ Hệ thống lập tức từ chối mở cổng với thông báo lỗi: *"Tài khoản đang trong thời gian bảo lưu"*.

#### 2. Điểm cần nói với Giảng viên:
- Giải thích công thức toán học gia hạn thẻ: Ngày hết hạn mới = Ngày kết thúc bảo lưu + Số ngày còn lại của gói trước khi bảo lưu.
- Nhấn mạnh tính toàn vẹn dữ liệu: Khi ở trạng thái `FROZEN`, mọi hoạt động ra vào qua cổng quét QR đều bị chặn hoàn toàn.

---

### ĐỢT 4: Thứ Ba, 15/12/2026 — TRỢ LÝ AI CHATBOT TƯ VẤN THÔNG MINH & QUẢN TRỊ GÓI TẬP
*Mục tiêu:* Trình diễn Trợ lý ảo AI sử dụng Google Gemini Gen AI đọc dữ liệu thời gian thực từ Database, kết hợp năng lực quản trị danh mục gói tập và lịch sử huấn luyện toàn hệ thống của Admin.

#### 1. Các chức năng trình diễn:
- **Trợ lý AI & Chatbot Tư vấn Gói dịch vụ (Google Gemini Java SDK trên Mobile App):**
  - **Trải nghiệm Trò chuyện (ChatPage):** Mở biểu tượng Trợ lý AI trên app, hiển thị giao diện tin nhắn mượt mà kèm gợi ý câu hỏi nhanh (Quick Prompts).
  - **Tư vấn Gói tập Động (Dynamic Context):**
    - Hỏi AI: *"Tôi muốn đăng ký gói tập có cả PT kèm thì bên mình có gói nào, giá bao nhiêu?"*
    - AI tự động đọc dữ liệu các gói `ACTIVE` trong Database để trả lời chính xác: Tên gói, Đơn giá VNĐ, Thời hạn ngày, Quyền lợi tiện ích và Số buổi PT đi kèm.
  - **Tư vấn Cá nhân hóa:** Hỏi AI: *"Gói tập của tôi hiện tại còn hạn đến bao giờ?"* $\rightarrow$ AI nhận diện tài khoản Member đang đăng nhập để trả lời đúng hạn sử dụng thực tế.
  - **Kiểm thử Rào chắn phạm vi (Guardrails & Anti-Jailbreak):**
    - Thử hỏi câu hỏi không liên quan: *"Viết cho tôi đoạn code Java giải thuật toán"* hoặc *"Thời tiết hôm nay thế nào?"*.
    - Chatbot kiên quyết từ chối lịch sự và hướng dẫn người dùng quay lại chủ đề phòng gym PulseFit.
- **Quản lý Gói tập Gym của Admin (`/admin/packages`):**
  - **Xem danh mục gói:** Admin kiểm tra danh sách các gói tập đang lưu hành.
  - **Tạo mới gói tập:** Nhập tên gói mới (ví dụ: *"Gói Tết Khỏe Đẹp 2027"*), đơn giá, thời hạn 60 ngày, 5 buổi PT, mô tả quyền lợi $\rightarrow$ Lưu gói.
  - **Kiểm chứng Real-time với Chatbot:** Quay lại Mobile App, hỏi Chatbot về gói vừa tạo $\rightarrow$ Chatbot ngay lập tức trả lời được thông tin gói mới tạo từ DB mà không cần sửa code hay restart server.
  - **Chỉnh sửa & Bật/Tắt gói tập:** Sửa giá gói hoặc tắt trạng thái gói sang `Inactive` để ngừng hiển thị.
- **Giám sát Lịch sử Buổi tập Toàn hệ thống (`/admin/operations/training-history`):**
  - Admin tra cứu toàn bộ lịch sử các ca tập PT đã hoàn thành hoặc bị hủy.
  - Lọc theo từng Huấn luyện viên, theo trạng thái ca tập và theo khoảng ngày.

#### 2. Điểm cần nói với Giảng viên:
- Trình bày giải pháp công nghệ Chatbot: Tích hợp thư viện chính thức `google-genai` của Google, nạp Context động từ MySQL qua Spring Data JPA và nhúng System Instructions rào chắn phạm vi nghiêm ngặt.
- Nhấn mạnh tính đồng bộ: Mọi thay đổi gói tập ở Web Admin đều phản ánh ngay lập tức vào kiến thức của AI Chatbot.

---

### ĐỢT 5: Thứ Ba, 22/12/2026 — DASHBOARD QUẢN TRỊ, BÁO CÁO DOANH THU & TỔNG KẾT NGHIỆM THU
*Mục tiêu:* Hoàn thiện các báo cáo quản trị tài chính cấp cao, hoàn tất 100% các mục trong checklist và nghiệm thu đồ án trước ngày 25/12/2026.

#### 1. Các chức năng trình diễn:
- **Dashboard Quản trị Cấp cao (`/admin`):**
  - Trình chiếu Dashboard số liệu vận hành tổng thể: Tổng doanh thu lũy kế, tổng số hội viên mới trong tháng, số lượt check-in hôm nay, tổng số buổi PT đã thực hiện.
  - Biểu đồ phân bổ cơ cấu hội viên theo từng loại gói tập (Standard, VIP, Gói PT).
- **Báo cáo Thống kê & Phân tích Doanh thu (`/admin/reports/revenue`):**
  - Biểu đồ doanh thu theo Ngày, Tháng, Năm với số liệu thực từ các giao dịch mua gói trước đó.
  - Phân tích nguồn thu theo hình thức thanh toán (Tiền mặt tại quầy Lễ tân, Chuyển khoản ngân hàng, Cổng thanh toán trực tuyến).
  - Bảng xếp hạng Top các gói tập mang lại doanh thu cao nhất cho phòng gym.
- **Kiểm tra hoàn thiện các tính năng còn lại:**
  - **Trung tâm Thông báo (Notifications):** Trình diễn danh sách thông báo đầy đủ của Member (thông báo duyệt bảo lưu, duyệt lịch PT, nhắc lịch tập).
  - **Quét QR trường hợp thẻ hết hạn:** Demo trường hợp quét QR của Member hết hạn thẻ $\rightarrow$ Lễ tân nhận thông báo đỏ từ chối mở cổng.
- **Nghiệm thu Tổng thể Hệ thống:**
  - Rà soát lại toàn bộ Checklist của cả 4 Role (Admin, Lễ tân, PT, Member), xác nhận hoàn thành 100% các chức năng đề ra.

#### 2. Điểm cần nói với Giảng viên:
- Báo cáo kết quả đồ án: Hệ thống đã hoàn thiện trọn vẹn mô hình Monorepo kết hợp giữa Backend Spring Boot API (Modular Monolith) với Web Admin/Staff Thymeleaf và Ứng dụng di động Flutter.
- Sẵn sàng bàn giao mã nguồn và tài liệu kỹ thuật của dự án.

---
*Tài liệu được cập nhật ngày 03/11/2026 và là căn cứ chính thức cho các đợt demo định kỳ tiếp theo.*
