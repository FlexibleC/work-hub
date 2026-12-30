# 03. Thiết kế Cơ sở dữ liệu & Giao thức Đồng bộ (Database & Sync Design)
**Hệ thống:** WorkHub v3.0.0  
**Tham chiếu mã nguồn:** [types.ts](file:///home/antigravity/work-hub/desktop/src/shared/types.ts), [Models.kt](file:///home/antigravity/work-hub/android/app/src/main/java/com/workhub/android/model/Models.kt), [workspace.schema.json](file:///home/antigravity/work-hub/shared/workspace.schema.json)

---

## 1. Mô hình Thực thể Quan hệ (ER Diagram)

```mermaid
erDiagram
    USER ||--|| WORKSPACE_DOC : owns
    USER ||--o{ DAILY_LOG_DOC : writes
    WORKSPACE_DOC ||--o{ PROJECT : contains
    WORKSPACE_DOC ||--o{ TASK_ITEM : contains
    PROJECT ||--o{ TASK_ITEM : groups
    PROJECT ||--o{ MILESTONE_ITEM : tracks
    PROJECT ||--o{ MEETING_NOTE_ITEM : records
    TASK_ITEM ||--o{ SUBTASK_ITEM : breaks_down
    TASK_ITEM ||--o{ RESCHEDULE_ENTRY : logs_history
```

---

## 2. Cấu trúc Lưu trữ trên Cloud Firestore (`workhub-db`)

- **Project ID:** `galvanized-agility-73zd3`
- **Database ID:** `workhub-db` (Edition: Enterprise, Free Tier Limited, Region: `asia-southeast1`)
- **Endpoint REST v1:** `https://firestore.googleapis.com/v1/projects/galvanized-agility-73zd3/databases/workhub-db/documents`

### 2.1 Collection `users/{userId}/workspaces/{docId}` (`docId = "main"`)
| Trường | Kiểu Firestore | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `ownerUid` | `string` | Bắt buộc, bất biến, `== userId`, `<= 128` ký tự | UID Firebase Auth của chủ sở hữu |
| `schemaVersion` | `integer` | Bắt buộc, `== 1` | Phiên bản schema JSON |
| `updatedAt` | `string` | Bắt buộc, ISO-8601 UTC, `<= 64` ký tự | Thời điểm cập nhật gần nhất |
| `payloadJson` | `string` | Bắt buộc, `<= 500.000` bytes | Toàn bộ `WorkspaceData` JSON |

### 2.2 Collection `users/{userId}/daily_logs/{dateId}` (`dateId = YYYY-MM-DD`)
| Trường | Kiểu Firestore | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `ownerUid` | `string` | Bắt buộc, bất biến, `== userId` | UID chủ sở hữu |
| `date` | `string` | Bắt buộc, bất biến, `== dateId`, regex `^[0-9]{4}-[0-9]{2}-[0-9]{2}$` | Ngày nhật ký |
| `updatedAt` | `string` | Bắt buộc, ISO-8601 UTC, `<= 64` ký tự | Thời điểm sửa gần nhất |
| `device` | `string` | Bắt buộc, `<= 64` ký tự | Thiết bị ghi (`android` / `windows-desktop`) |
| `doneSection` | `string` | Bắt buộc, `<= 20.000` ký tự | Nội dung đã thực hiện |
| `statusSection` | `string` | Bắt buộc, `<= 20.000` ký tự | Thực trạng & vướng mắc |
| `planSection` | `string` | Bắt buộc, `<= 20.000` ký tự | Kế hoạch & lịch ngày mai |

---

## 3. Từ điển Dữ liệu (Data Dictionary — `WorkspaceData`)

### 3.1 `Project`
| Trường | Kiểu | Giá trị hợp lệ / Mặc định | Ý nghĩa |
| :--- | :--- | :--- | :--- |
| `id` | `string` | `"personal"`, `"proj-..."` | Định danh duy nhất |
| `name` | `string` | Chuỗi không rỗng | Tên dự án hoặc nhóm việc |
| `description` | `string` | `""` | Mô tả ngắn |
| `color` | `string` | Hex `#2563EB` | Màu nhận diện trên UI |
| `category` | `enum` | `project` \| `personal` | Phân loại dự án / cá nhân |
| `status` | `enum` | `active` \| `on_hold` \| `completed` \| `archived` | Trạng thái dự án |
| `milestones` | `MilestoneItem[]` | `[]` | Cột mốc bàn giao (`id`, `title`, `targetDate`, `done`) |
| `meetingNotes` | `MeetingNoteItem[]` | `[]` | Biên bản họp (`id`, `date`, `title`, `content`) |
| `updatedAt` | `string` | ISO-8601 UTC | Dấu thời gian phục vụ LWW |
| `deleted` | `boolean` | `false` | Cờ xóa mềm (Tombstone) |

### 3.2 `TaskItem`
| Trường | Kiểu | Giá trị hợp lệ / Mặc định | Ý nghĩa |
| :--- | :--- | :--- | :--- |
| `id` | `string` | `"task-..."` | Định danh duy nhất |
| `projectId` | `string \| null` | `"personal"` | Khóa ngoại tới `Project.id` |
| `title`, `notes` | `string` | `""` | Tiêu đề & ghi chú chi tiết |
| `status` | `enum` | `todo` \| `in_progress` \| `blocked` \| `done` | Trạng thái thực thi |
| `priority` | `enum` | `low` \| `medium` \| `high` \| `urgent` | Mức độ ưu tiên |
| `progress` | `integer` | `0..100` | Phần trăm hoàn thành |
| `scheduledDate`, `dueDate` | `string \| null` | `YYYY-MM-DD` | Ngày dự kiến làm & hạn chót |
| `isInbox` | `boolean` | `false` | Đánh dấu việc ghi nhanh chưa phân loại |
| `estimatedMinutes`, `actualMinutes` | `integer` | `30`, `0` | Thời lượng dự kiến & thực tế (Pomodoro) |
| `timeBlockStart` | `string \| null` | `HH:mm` | Khung giờ bắt đầu trong ngày |
| `reminderAt` | `string \| null` | `YYYY-MM-DDTHH:mm` | Lịch báo thức riêng của công việc |
| `recurrence` | `enum` | `none` \| `daily` \| `weekly` \| `monthly` | Chu kỳ lặp lại |
| `tags` | `string[]` | `[]` | Nhãn ngữ cảnh (`#họp`, `#chờ-khách`, ...) |
| `eisenhower` | `enum` | `do_now` \| `schedule` \| `delegate` \| `eliminate` | Góc phần tư Ma trận Eisenhower |
| `links` | `string[]` | `[]` | Danh sách URL tài liệu đính kèm |
| `subtasks` | `SubtaskItem[]` | `[]` | Checklist đầu việc con |
| `rescheduleHistory` | `RescheduleEntry[]` | `[]` | Lịch sử dời lịch (`fromDate`, `toDate`, `reason`, `at`) |
| `createdAt`, `updatedAt` | `string` | ISO-8601 UTC | Thời điểm tạo & sửa gần nhất |
| `deleted` | `boolean` | `false` | Cờ xóa mềm (Tombstone) |

### 3.3 `WorkspaceSettings`
- `dailyReviewEnabled` (`boolean`): Bật/tắt thông báo nhắc lịch ngày.
- `dailyReviewTime` (`HH:mm`): Giờ nhắc chốt ngày buổi tối (mặc định `17:30`).
- `morningPlanTime` (`HH:mm`): Giờ nhắc lên kế hoạch sáng (mặc định `08:30`).
- `dailyCapacityMinutes` (`integer`): Quỹ giờ làm việc trong ngày (mặc định `480` = 8h).
- `pomodoroMinutes` (`integer`): Thời lượng 1 phiên tập trung (mặc định `25` phút).
- `autoSyncIntervalMinutes` (`integer`): Chu kỳ đồng bộ nền trên Windows.
- `theme` (`light` \| `dark`): Giao diện sáng/tối.

---

## 4. Lưu trữ Cục bộ & Sao lưu Google Drive
- **Bộ nhớ cục bộ:**
  - Windows: `%APPDATA%/workhub-desktop/workhub-data/`
  - Android: `/data/data/com.workhub.android/files/workhub-data/`
- **Cấu trúc Google Drive (`My Drive/WorkHub/`):**
  - `workspace.json`: Bản sao lưu JSON đầy đủ (hỗ trợ xuất/nhập gộp qua SAF trên Android hoặc nút Xuất/Nhập trên Windows).
  - `daily-logs/YYYY-MM-DD.md`: Nhật ký Markdown có YAML frontmatter (`date`, `updatedAt`, `device`).
  - `releases/app-debug.apk`: File cài đặt Android mới nhất.
  - `docs/`: Bộ tài liệu kỹ thuật dự án.
