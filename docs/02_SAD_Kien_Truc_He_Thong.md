# 02. Tài liệu Thiết kế Kiến trúc Hệ thống (SAD — System Architecture Document)
**Chuẩn tham chiếu:** ISO/IEC/IEEE 42010  
**Hệ thống:** WorkHub v3.0.0

---

## 1. Kiến trúc Tổng thể

WorkHub áp dụng kiến trúc **Cloud-First (Cloud as Single Source of Truth)**: **Google Cloud Firestore (`workhub-db`)** là kho dữ liệu chuẩn trung tâm cho cả **Windows** và **Android**. Mọi thao tác đọc (khởi động, `focus`/`onResume`, polling 15 giây) và ghi (tạo/sửa/xóa dự án, công việc, nhật ký) đều ưu tiên thực hiện trực tiếp lên Cloud Firestore; bộ nhớ cục bộ (`workhub-data/`) chỉ đóng vai trò **Read-Through Cache** và **Offline Fallback Queue** (`pending-sync.flag`) khi tạm thời mất kết nối mạng.

```mermaid
flowchart LR
    subgraph WIN["Windows Desktop (Electron + React)"]
        WUI["Renderer UI (App.tsx / WorkHubV3Views.tsx)"]
        WIPC["Preload IPC Bridge"]
        WMAIN["Main Process (main.ts + Tray)"]
        WSCHED["Scheduler (Toast Notifications)"]
        WSTORE["LocalStorage (workspace.json, *.md)"]
        WSYNC["FirebaseCloudSync (cloudSync.ts)"]
        WUI <--> WIPC <--> WMAIN
        WMAIN --> WSCHED
        WMAIN <--> WSTORE
        WMAIN <--> WSYNC
    end

    subgraph AND["Android App (Kotlin + Jetpack Compose)"]
        AUI["Compose UI (WorkHubApp.kt / V3Views.kt)"]
        AWIDGET["Home Widget (WorkHubWidgetProvider)"]
        AALARM["AlarmManager + BootReceiver"]
        AREPO["LocalRepository (filesDir/workhub-data)"]
        ASYNC["FirebaseCloudSyncManager"]
        AUI <--> AREPO
        AUI --> AWIDGET
        AUI --> AALARM
        AREPO <--> ASYNC
    end

    subgraph GCP["Google Cloud Starter Tier (galvanized-agility-73zd3)"]
        RELAY["Cloud Run HTTPS Auth Relay (workhub-auth)"]
        FAUTH["Firebase Auth (Google Sign-In)"]
        FS["Cloud Firestore (workhub-db)"]
        RELAY <--> FAUTH
    end

    WSYNC <-->|"REST v1 + ID Token"| FS
    ASYNC <-->|"REST v1 + ID Token"| FS
    WMAIN -.->|"Loopback HTTP /done"| RELAY
    AUI -.->|"Deep Link workhub://auth-callback"| RELAY
```

---

## 2. Kiến trúc Thành phần Chi tiết

### 2.1 Windows Desktop (`desktop/`)
- **Main Process ([main.ts](file:///home/antigravity/work-hub/desktop/src/main/main.ts)):** Quản lý vòng đời cửa sổ, khay hệ thống (System Tray), tự khởi động cùng Windows (`app.setLoginItemSettings`), định kỳ tự đồng bộ nền và đăng ký các kênh IPC an toàn.
- **Preload Bridge ([preload.ts](file:///home/antigravity/work-hub/desktop/src/preload/preload.ts)):** Sử dụng `contextBridge` với `contextIsolation: true` và `nodeIntegration: false` để phơi bày API `window.workhub`.
- **Scheduler ([scheduler.ts](file:///home/antigravity/work-hub/desktop/src/main/scheduler.ts)):** Quét chu kỳ 30 giây kiểm tra 3 loại nhắc việc: Kế hoạch sáng (`morningPlanTime`), Chốt ngày tối (`dailyReviewTime`), và Nhắc việc riêng từng công việc (`reminderAt`).
- **Renderer ([App.tsx](file:///home/antigravity/work-hub/desktop/src/renderer/App.tsx), [WorkHubV3Views.tsx](file:///home/antigravity/work-hub/desktop/src/renderer/components/WorkHubV3Views.tsx)):** Giao diện React 18 + Vite, hỗ trợ Light/Dark Theme qua CSS variables.

### 2.2 Android Application (`android/`)
- **UI Layer ([WorkHubApp.kt](file:///home/antigravity/work-hub/android/app/src/main/java/com/workhub/android/ui/WorkHubApp.kt), [AnalyticsScreen.kt](file:///home/antigravity/work-hub/android/app/src/main/java/com/workhub/android/ui/AnalyticsScreen.kt), [V3Views.kt](file:///home/antigravity/work-hub/android/app/src/main/java/com/workhub/android/ui/V3Views.kt)):** Jetpack Compose Material 3, sử dụng `FlowRow` và `IntrinsicSize.Min` để thích ứng màn hình điện thoại hẹp.
- **Notification & Alarm Layer ([DailyReminderScheduler.kt](file:///home/antigravity/work-hub/android/app/src/main/java/com/workhub/android/notifications/DailyReminderScheduler.kt), [DailyReminderReceiver.kt](file:///home/antigravity/work-hub/android/app/src/main/java/com/workhub/android/notifications/DailyReminderReceiver.kt), [TaskReminderReceiver.kt](file:///home/antigravity/work-hub/android/app/src/main/java/com/workhub/android/notifications/TaskReminderReceiver.kt), [BootReceiver.kt](file:///home/antigravity/work-hub/android/app/src/main/java/com/workhub/android/notifications/BootReceiver.kt)):** Sử dụng `AlarmManager.setExactAndAllowWhileIdle` để báo thức đúng giờ ngay cả khi máy ở chế độ Doze, và tự đặt lại lịch sau khi khởi động lại thiết bị.
- **Home Screen Widget ([WorkHubWidgetProvider.kt](file:///home/antigravity/work-hub/android/app/src/main/java/com/workhub/android/widget/WorkHubWidgetProvider.kt)):** Hiển thị danh sách công việc hôm nay ngoài màn hình chính Android, tự làm mới mỗi khi lưu hoặc đồng bộ.

---

## 3. Luồng Xác thực Google Cloud (`workhub-auth` Relay)

Để tránh lỗi chặn cookie bên thứ ba trên Chrome Android khi chuyển hướng từ `http://localhost` và tránh phụ thuộc khóa SHA-1 của Play Services, hệ thống sử dụng dịch vụ **HTTPS Auth Relay** chạy trên Cloud Run (`https://workhub-auth-1009756038728.asia-southeast1.run.app`):

```mermaid
sequenceDiagram
    participant User as Người dùng
    participant App as WorkHub App (Android / Windows)
    participant Browser as Trình duyệt (Chrome / Edge)
    participant Relay as Cloud Run (workhub-auth)
    participant Auth as Firebase Auth (Google)

    User->>App: Nhấn "Đăng nhập Google (Google Cloud)"
    App->>Browser: Mở URL workhub-auth/?platform=android|windows
    Browser->>Relay: Tải trang đăng nhập HTTPS chính thức
    User->>Relay: Nhấn "Đăng nhập bằng tài khoản Google"
    Relay->>Auth: signInWithPopup(GoogleAuthProvider)
    Auth-->>Relay: Trả về uid, email, idToken, refreshToken
    alt Android
        Relay->>App: Chuyển hướng workhub://auth-callback#uid=...&idToken=...
    else Windows
        Relay->>App: POST http://127.0.0.1:<port>/done (JSON payload)
    end
    App->>App: Lưu CloudAuthSession & gọi syncNow()
```

---

## 4. Chiến lược Đồng bộ Cloud-First & Chống Xung đột
1. **Cloud-First Read (Cloud làm chuẩn):** Khi khởi động app, quay lại foreground (`focus`/`onResume`), hoặc theo chu kỳ **15 giây**, app kéo trạng thái mới nhất từ Firestore `workhub-db` làm nguồn chuẩn. Nếu không có cờ `pending-sync.flag`, bản trên Cloud luôn được ưu tiên tuyệt đối.
2. **Cloud-First Write & Offline Fallback Queue:** Mọi thao tác lưu (`saveWorkspaceCloudFirst`, `saveDailyLogCloudFirst`) gửi trực tiếp lên Firestore REST API trước. Nếu mất mạng, app ghi tạm vào bộ nhớ đệm cục bộ, bật `pending-sync.flag` và hiển thị cảnh báo Offline trên UI; ngay khi có mạng trở lại, app gộp LWW và đẩy bù lên Cloud.
3. **Gộp cấp bản ghi (Record-Level LWW) & Xóa mềm (Tombstone):** Khi có xung đột offline, `SyncEngine` so sánh từng `Project` / `TaskItem` theo `updatedAt`, hợp nhất `rescheduleHistory` theo tập hợp duy nhất `(at, fromDate, toDate)`, và dùng `deleted: true` để đồng bộ trạng thái xóa.
4. **Tự động làm mới Token:** Trước mỗi lần gọi Firestore REST API, nếu `idToken` hết hạn (55 phút), client tự động gọi `https://securetoken.googleapis.com/v1/token` bằng `refreshToken` để lấy `idToken` mới.
