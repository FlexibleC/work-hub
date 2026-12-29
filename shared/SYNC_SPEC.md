# WorkHub — Chuẩn Dữ liệu & Đồng bộ Google Drive

Tài liệu này định nghĩa chuẩn lưu trữ chung trên Google Drive để **Ứng dụng Windows (Electron)** và **Ứng dụng Android (Kotlin)** đồng bộ dữ liệu hai chiều một cách nhất quán, an toàn và có thể đọc trực tiếp trên Google Drive.

## 1. Cấu trúc thư mục trên Google Drive

Ứng dụng tạo một thư mục hiển thị công khai trong **My Drive** của người dùng:

```text
My Drive/
└── WorkHub/
    ├── workspace.json          # Danh sách dự án, công việc, lịch sử dời lịch, cấu hình nhắc việc
    └── daily-logs/
        ├── 2026-12-28.md       # Nhật ký công việc hàng ngày (Markdown + YAML frontmatter)
        └── 2026-12-29.md
```

## 2. Cơ chế gộp dữ liệu (Conflict-Free LWW Merge)

Để tránh ghi đè dữ liệu khi người dùng chỉnh sửa trên cả điện thoại Android và máy tính Windows trước khi đồng bộ:
- Mỗi bản ghi (`Project`, `Task`) có trường `id`, `updatedAt` (ISO-8601 UTC), và `deleted` (tombstone soft-delete).
- Khi đồng bộ `workspace.json`:
  1. Tải bản `workspace.json` mới nhất từ Google Drive (nếu có).
  2. Gộp `projects` và `tasks` theo `id`: bản ghi nào có `updatedAt` mới hơn sẽ thắng.
  3. Gộp `rescheduleHistory` theo tập hợp duy nhất `(at, fromDate, toDate)` để không mất lịch sử dời lịch.
  4. Gộp `settings` theo `settings.updatedAt`.
  5. Ghi kết quả gộp vào bộ nhớ cục bộ và tải lên lại Google Drive.
- Khi đồng bộ `daily-logs/YYYY-MM-DD.md`:
  1. Đọc `updatedAt` trong phần YAML frontmatter của cả bản cục bộ và bản trên Google Drive.
  2. Bản có `updatedAt` mới hơn sẽ được giữ làm bản chuẩn và đồng bộ ngược sang đầu còn lại.

## 3. Quy ước định dạng `daily-logs/YYYY-MM-DD.md`

```markdown
---
date: 2026-12-28
updatedAt: 2026-12-28T17:35:00Z
device: windows-desktop
---

# Nhật ký công việc - 2026-12-28

## Nội dung đã thực hiện
- ...

## Thực trạng & Vướng mắc
- ...

## Kế hoạch & Lịch ngày mai
- ...
```

## 4. Phạm vi quyền Google Drive (OAuth Scope)

- `https://www.googleapis.com/auth/drive.file` (Khuyến nghị — chỉ truy cập thư mục và file do chính ứng dụng tạo ra, an toàn tuyệt đối cho các dữ liệu khác trên Drive của bạn).
