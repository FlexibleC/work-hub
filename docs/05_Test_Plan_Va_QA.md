# 05. Kế hoạch Kiểm thử & Đảm bảo Chất lượng (Test Plan & QA)
**Chuẩn tham chiếu:** ISO/IEC/IEEE 29119 (IEEE 829)  
**Hệ thống:** WorkHub v3.0.0

---

## 1. Chiến lược Kiểm thử
Hệ thống được kiểm thử ở 4 cấp độ trước mỗi lần phát hành:
1. **Kiểm thử đơn vị (Unit Testing):** Kiểm tra thuật toán gộp LWW (`mergeWorkspaces`, `mergeDailyLogs`), hợp nhất `rescheduleHistory` và phân tích/tuần tự hóa Markdown (`parseDailyLogMarkdown`, `serializeDailyLogMarkdown`) trên cả TypeScript (`node:test`) và Kotlin (`JUnit 4`).
2. **Kiểm thử biên dịch & Đóng gói (Build Verification):** Biên dịch TypeScript (`tsc -p tsconfig.main.json`), đóng gói Vite (`vite build`), biên dịch Android Kotlin + Gradle (`assembleDebug`), và đóng gói Windows Installer (`.exe`) qua GitHub Actions.
3. **Kiểm toán bảo mật (Security Rules Audit):** Đánh giá độc lập tệp `firestore.rules` theo thang điểm 1–5 trước khi phát hành lên `workhub-db`.
4. **Kiểm thử chức năng đầu-cuối (Manual E2E & Device QA):** Kiểm tra luồng đăng nhập Google Cloud, đồng bộ hai chiều Android ↔ Windows, hiển thị Light/Dark Mode trên màn hình hẹp Android, thông báo `AlarmManager` / Windows Toast, và Widget màn hình chính.

---

## 2. Ma trận Ca kiểm thử (Test Cases)

| Mã TC | Nhóm | Kịch bản kiểm thử | Kết quả mong đợi | Trạng thái (v3.0.0) |
| :--- | :--- | :--- | :--- | :--- |
| **TC-01** | Sync Engine | Sửa cùng 1 `TaskItem` trên Android (`updatedAt` mới hơn) và Windows (`updatedAt` cũ hơn) kèm lịch sử dời lịch khác nhau. | Giữ bản có `updatedAt` mới hơn và hợp nhất đủ cả 2 mục `rescheduleHistory`. | **PASS** (Automated) |
| **TC-02** | Daily Log | Tuần tự hóa `DailyLog` sang Markdown có YAML frontmatter, đọc ngược lại và gộp bản mới hơn. | Bảo toàn nguyên vẹn `date`, `updatedAt`, `device` và 3 mục nội dung. | **PASS** (Automated) |
| **TC-03** | Security Rules | Kiểm toán `firestore.rules` với các vector tấn công: đọc chéo user, sửa `ownerUid`, vượt giới hạn kích thước, thiếu xác thực. | Chặn toàn bộ truy cập trái phép; điểm kiểm toán >= 4/5. | **PASS (5/5)** |
| **TC-04** | Auth Relay | Đăng nhập Google trên Android qua `workhub-auth` (HTTPS Cloud Run) và quay lại app qua `workhub://auth-callback`. | Nhận đủ `uid`, `email`, `idToken`, `refreshToken` và tự động đồng bộ `workhub-db`. | **PASS** |
| **TC-05** | Recurring | Đánh dấu `done` cho công việc có `recurrence = weekly`. | Tự động sinh công việc kỳ mới (+7 ngày), tiến độ `0%`, checklist reset. | **PASS** |
| **TC-06** | Capacity | Thêm nhiều công việc trong ngày vượt quá `dailyCapacityMinutes` (480p). | Thanh quỹ giờ chuyển màu đỏ và hiện cảnh báo quá tải chính xác số phút dư. | **PASS** |
| **TC-07** | Pomodoro | Bắt đầu Pomodoro trên một công việc và bấm chốt phiên sau N phút. | `actualMinutes` của công việc tăng thêm N phút; Dashboard & Báo cáo tuần cập nhật. | **PASS** |
| **TC-08** | Notifications | Đặt `reminderAt` trên Android & Windows; bấm nút *Thử báo* trong Thiết lập. | Windows hiện Toast Notification; Android kích hoạt `TaskReminderReceiver` / `DailyReminderReceiver`. | **PASS** |
| **TC-09** | Mobile UI | Mở danh sách công việc có tiêu đề dài, nhiều `#tag`, 3 nhãn trên màn hình `360dp`. | `FlowRow` tự xuống dòng gọn gàng, không bẻ dọc chữ, thanh viền trái khớp chiều cao. | **PASS** |

---

## 3. Lệnh chạy Kiểm thử Tự động

### Desktop (`desktop/`)
```bash
cd desktop
npm run build && npm test
```
*Kết quả thực tế v3.0.0:* `tsc` + `vite build` thành công; `2/2` unit tests PASS (`sync.test.ts`).

### Android (`android/`)
```bash
cd android
gradle testDebugUnitTest assembleDebug --no-daemon
```
*Kết quả thực tế v3.0.0:* `42 actionable tasks`, `SyncEngineTest` PASS, xuất thành công `app/build/outputs/apk/debug/app-debug.apk`.
