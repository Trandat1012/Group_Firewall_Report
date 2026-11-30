# PulseFit Mobile App

Ứng dụng Flutter dùng chung cho hội viên và huấn luyện viên. Chức năng được hiển thị theo vai trò đăng nhập, bao gồm hồ sơ, huấn luyện viên, lịch khả dụng, đặt và quản lý lịch tập, thông báo và đánh giá buổi tập.

Ứng dụng gọi trực tiếp `gym-api`. API mặc định là `http://10.0.2.2:8080` trên Android Emulator và `http://localhost:8080` trên Web, Windows và các môi trường local khác.

## Chạy ứng dụng

```powershell
flutter pub get
flutter run
```

Để dùng backend trên một máy khác trong mạng nội bộ:

```powershell
flutter run --dart-define=API_BASE_URL=http://192.168.1.10:8080
```
