# WorkHub — Ứng dụng Quản lý Công việc Đa Dự án & Nhật ký Hàng ngày

**WorkHub** gồm hai ứng dụng native độc lập cho **Windows (Electron + React + TypeScript)** và **Android (Kotlin + Jetpack Compose)**, dùng chung một chuẩn dữ liệu mở trên **Google Drive (`My Drive/WorkHub/`)** và hỗ trợ **thông báo hệ thống tức thời** trên cả điện thoại lẫn máy tính.

## Tính năng chính
- **Quản lý đa dự án & việc cá nhân:** Theo dõi song song nhiều dự án với thanh tiến độ riêng biệt và tách rõ nhóm công việc cá nhân.
- **Cập nhật thực trạng & Dời lịch thông minh:** Kéo thanh tiến độ (0–100%), đổi trạng thái (`Chưa làm`, `Đang làm`, `Đang vướng`, `Hoàn thành`), dời lịch 1 chạm (`Ngày mai`, `+3 ngày`, `Tuần sau` hoặc chọn ngày) kèm lưu lại **lịch sử lý do dời lịch**.
- **Quy trình Chốt ngày & Nhật ký Markdown:** Mỗi ngày được lưu thành file `WorkHub/daily-logs/YYYY-MM-DD.md` rõ ràng, có thể mở xem trực tiếp trên Google Drive.
- **Thông báo tức thời trên cả 2 thiết bị:**
  - **Windows:** Chạy ngầm ở khay hệ thống (System Tray), tự khởi động cùng Windows và gửi Windows Toast Notification đúng giờ chốt ngày.
  - **Android:** Dùng `AlarmManager` (`setExactAndAllowWhileIdle`) + `BootReceiver`, báo thức chính xác ngay cả khi tắt màn hình hoặc khởi động lại máy; chạm thông báo mở thẳng màn hình **Chốt ngày & Ghi nhật ký**.
- **Đồng bộ hai chiều Google Drive chống xung đột (LWW Merge):** Tự động gộp thay đổi theo từng dự án/công việc/ngày nhật ký thay vì ghi đè toàn bộ file.

## Cấu trúc thư mục
- `shared/` — Đặc tả đồng bộ ([SYNC_SPEC.md](shared/SYNC_SPEC.md)) và JSON Schema ([workspace.schema.json](shared/workspace.schema.json)).
- `desktop/` — Ứng dụng Windows (Electron + React + TypeScript).
- `android/` — Ứng dụng Android (Kotlin + Jetpack Compose + Material 3).
- `docs/GOOGLE_DRIVE_SETUP.md` — Hướng dẫn tạo OAuth Client ID cho Google Drive.
- `.github/workflows/build.yml` — Tự động đóng gói file cài đặt Windows `.exe` và Android `.apk` qua GitHub Actions.

## Cách build nhanh
### Windows Desktop (`desktop/`)
```bash
cd desktop
npm install
npm run dev       # Chạy thử
npm run dist:win  # Đóng gói file cài đặt .exe & portable .exe trên Windows
```

### Android (`android/`)
```bash
cd android
gradle assembleDebug
# File APK nằm tại: android/app/build/outputs/apk/debug/app-debug.apk
```
