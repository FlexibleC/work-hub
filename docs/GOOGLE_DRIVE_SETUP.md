# Hướng dẫn đồng bộ Google Drive cho WorkHub (Windows + Android v2.0)

WorkHub hỗ trợ **2 cách đồng bộ Google Drive**:

---

## Cách 1: Đồng bộ tự động 2 chiều qua Google Drive API (Khuyên dùng)
> **Điểm mới ở v2.0:** Cả **Windows** và **Android** đều dùng chung **đúng 1 bộ OAuth Client ID & Client Secret (loại Desktop app)** với cơ chế OAuth 2.0 PKCE loopback. Bạn **không cần** đăng ký mã SHA-1 Android hay cấu hình Google Play Services nữa!

### Bước 1: Bật Google Drive API
1. Truy cập [Google Cloud Console](https://console.cloud.google.com/) → Tạo một Project mới (ví dụ `WorkHub-Sync`).
2. Vào **APIs & Services → Library**, tìm **Google Drive API** và nhấn **Enable**.

### Bước 2: Cấu hình OAuth Consent Screen
1. Vào **Google Auth Platform → Audience** (hoặc **OAuth consent screen**), chọn **External**, đặt tên ứng dụng là `WorkHub`.
2. Ở mục **Test users**, thêm email Gmail cá nhân của bạn.
3. Ở mục **Scopes**, thêm `https://www.googleapis.com/auth/drive.file` và `email`.

### Bước 3: Tạo 1 OAuth Client ID duy nhất cho cả Windows & Android
1. Vào **Credentials → Create Credentials → OAuth client ID**.
2. Chọn Application type: **Desktop app**, đặt tên `WorkHub Desktop & Android`.
3. Lưu lại **Client ID** và **Client Secret**.
4. Dán cùng bộ **Client ID** & **Client Secret** này vào tab **Thiết lập → Đồng bộ Google Drive** trên cả ứng dụng Windows và Android, sau đó bấm **Đăng nhập Google** là hai thiết bị tự động đồng bộ hai chiều vào thư mục `My Drive/WorkHub/`!

---

## Cách 2: Đồng bộ nhanh không cần API Key (Android & Windows)
Nếu bạn chưa muốn tạo Client ID trên Google Cloud Console:
- Trên **Android**, vào **Thiết lập → Đồng bộ nhanh qua tệp Google Drive**:
  - Bấm **Lưu lên Drive** hoặc **Mở & Gộp từ Drive** → Android sẽ mở trực tiếp trình chọn tệp hệ thống, bạn chọn tài khoản **Google Drive → thư mục `WorkHub/workspace.json`**.
- Trên **Windows**, dùng nút **Xuất / Nhập file JSON** trong mục **Thiết lập** (hoặc chọn trực tiếp file `workspace.json` trong thư mục Google Drive for Desktop nếu bạn có cài Google Drive trên máy tính).
