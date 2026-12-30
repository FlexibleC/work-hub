# 06. Hướng dẫn Triển khai, CI/CD & Vận hành (Deployment & Operations Runbook)
**Hệ thống:** WorkHub v3.0.0

---

## 1. Tài nguyên Hạ tầng Google Cloud
- **Tài khoản quản trị:** `mrtungnt.work@gmail.com`
- **Project ID:** `galvanized-agility-73zd3` (Gói **Starter Tier** — miễn phí, không gắn billing)
- **Region mặc định:** `asia-southeast1` (Singapore)
- **Dịch vụ đang chạy:**
  - **Cloud Firestore:** Database `workhub-db` (Edition: Enterprise, `--free-tier-limited`, Realtime Updates Enabled).
  - **Firebase Auth:** Web App `1:1009756038728:web:548832bb61f65e61491a7d`, Provider Google Sign-In đã bật và cấp phép cho `workhub-auth-1009756038728.asia-southeast1.run.app`, `workhub-auth-vnvekizgia-as.a.run.app`, `localhost`.
  - **Cloud Run (`workhub-auth`):** Mã nguồn tại [auth-relay/](file:///home/antigravity/work-hub/auth-relay/server.js), URL: `https://workhub-auth-1009756038728.asia-southeast1.run.app`.

---

## 2. Quy trình CI/CD (GitHub Actions)
Tệp cấu hình: [.github/workflows/build.yml](file:///home/antigravity/work-hub/.github/workflows/build.yml)

Mỗi khi có `push` lên nhánh `main` (hoặc chạy thủ công `workflow_dispatch`), GitHub Actions tự động thực hiện 2 job song song:
1. **`build-windows` (`windows-latest`):**
   - Cài Node.js 22 → `npm install` → `npm test` → `npm run dist:win`.
   - Xuất artifact **`workhub-windows-installer`** chứa bộ cài đặt `.exe` (NSIS) và bản chạy trực tiếp Portable `.exe`.
2. **`build-android` (`ubuntu-latest`):**
   - Cài Temurin JDK 17 + Gradle → `gradle testDebugUnitTest assembleDebug`.
   - Xuất artifact **`workhub-android-apk`** chứa tệp `app-debug.apk`.

---

## 3. Lệnh Triển khai Thủ công khi Bảo trì

### 3.1 Cập nhật Firestore Security Rules
```bash
gcloud alpha firebase security-rules release "cloud.firestore/workhub-db" \
  --source=firestore.rules \
  --project="galvanized-agility-73zd3" \
  --billing-project="galvanized-agility-73zd3" \
  --quiet
```

### 3.2 Triển khai lại Cloud Run Auth Relay (`auth-relay/`)
```bash
cd auth-relay
CLOUDSDK_CORE_INTERACTIVE_UX_STYLE=OFF gcloud alpha run deploy workhub-auth \
  --project="galvanized-agility-73zd3" \
  --billing-project="galvanized-agility-73zd3" \
  --source . --no-build --base-image=nodejs22 --run-upload \
  --region=asia-southeast1 --allow-unauthenticated \
  --max=1 --no-cpu-boost --labels=managed-by=antigravity --quiet
```

---

## 4. Xử lý Sự cố Thường gặp
- **Android không tự chuyển về app sau khi đăng nhập Google:** Trên trang xác thực Cloud Run có nút màu xanh **"Mở lại ứng dụng WorkHub"** (`workhub://auth-callback#...`) — chỉ cần chạm trực tiếp nút này nếu trình duyệt chặn tự động chuyển app.
- **Thông báo Android không kêu đúng giờ trên một số máy Xiaomi/Oppo/Samsung:** Vào *Cài đặt điện thoại → Ứng dụng → WorkHub → Pin* và chọn **Không hạn chế (Unrestricted)**, đồng thời cấp quyền **Báo thức & lời nhắc (Alarms & reminders)**.
- **Quên giờ đồng bộ trên Windows:** Chuột phải vào biểu tượng **WorkHub** ở khay hệ thống (góc dưới bên phải màn hình Windows) → chọn **Đồng bộ Google Cloud ngay**.
