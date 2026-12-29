# Hướng dẫn thiết lập Google Drive API cho WorkHub (Windows + Android)

WorkHub sử dụng **Google Drive API v3** với quyền `drive.file` (chỉ truy cập thư mục `My Drive/WorkHub/` do chính ứng dụng tạo ra, không đụng tới các file khác trên Drive của bạn).

---

## Bước 1: Tạo dự án trên Google Cloud Console
1. Truy cập [Google Cloud Console](https://console.cloud.google.com/) và đăng nhập tài khoản Google của bạn.
2. Tạo một Project mới (ví dụ: `WorkHub-Sync`).
3. Vào **APIs & Services → Library**, tìm **Google Drive API** và nhấn **Enable**.

## Bước 2: Cấu hình OAuth Consent Screen
1. Vào **APIs & Services → OAuth consent screen** (hoặc **Google Auth Platform → Audience**).
2. Chọn **External**, đặt tên ứng dụng là `WorkHub`.
3. Ở mục **Test users**, thêm địa chỉ Gmail cá nhân của bạn (bắt buộc khi app ở chế độ Testing).
4. Ở mục **Scopes**, thêm `https://www.googleapis.com/auth/drive.file` và `email`.

## Bước 3: Tạo OAuth Client ID cho Windows Desktop
1. Vào **Credentials → Create Credentials → OAuth client ID**.
2. Chọn Application type: **Desktop app**, đặt tên `WorkHub Windows`.
3. Lưu lại **Client ID** và **Client Secret**.
4. Mở ứng dụng **WorkHub trên Windows → Cài đặt & Drive**, dán Client ID và Client Secret rồi nhấn **Đăng nhập Google & Đồng bộ ngay**.

## Bước 4: Tạo OAuth Client ID cho Android
1. Lấy mã **SHA-1** của bản build Android:
   - Debug keystore (mặc định trên máy dev):
     ```bash
     keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
     ```
2. Vào **Credentials → Create Credentials → OAuth client ID**.
3. Chọn Application type: **Android**.
   - Package name: `com.workhub.android`
   - SHA-1 certificate fingerprint: dán mã SHA-1 vừa lấy ở trên.
4. Nhấn **Create**. Sau đó cài file `.apk` lên điện thoại Android, mở **Cài đặt → Đăng nhập Google** là đồng bộ ngay với cùng thư mục `My Drive/WorkHub/`!

---

## Cấu trúc file bạn sẽ thấy trên Google Drive
```text
My Drive/
└── WorkHub/
    ├── workspace.json          # Toàn bộ dự án, công việc, lịch sử dời lịch, giờ nhắc
    └── daily-logs/
        ├── 2026-12-28.md       # Nhật ký làm việc từng ngày (đọc được trực tiếp bằng Markdown/Docs)
        └── 2026-12-29.md
```
