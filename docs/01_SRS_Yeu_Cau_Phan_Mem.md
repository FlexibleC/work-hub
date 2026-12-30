# 01. Đặc tả Yêu cầu Phần mềm (SRS — Software Requirements Specification)
**Chuẩn tham chiếu:** ISO/IEC/IEEE 29148 (IEEE 830)  
**Hệ thống:** WorkHub v3.0.0 (Windows Desktop + Android Mobile)

---

## 1. Giới thiệu & Mục tiêu
### 1.1 Mục đích
**WorkHub** được xây dựng để giải quyết bài toán quy hoạch, giám sát, quản lý và ghi chú công việc cho cá nhân đang tham gia **nhiều dự án song song** đồng thời có **nhiều đầu việc cá nhân**. Hệ thống hỗ trợ ghi nhật ký làm việc hàng ngày, cập nhật thực trạng, lên lịch lại (reschedule), thống kê hiệu suất và gửi **thông báo tức thời** trên cả máy tính Windows và điện thoại Android.

### 1.2 Phạm vi hệ thống
- **Ứng dụng Windows Desktop:** Ứng dụng native xây dựng trên Electron 33 + React 18 + TypeScript, chạy nền ở khay hệ thống (System Tray) và tự khởi chạy cùng Windows.
- **Ứng dụng Android:** Ứng dụng native xây dựng trên Kotlin + Jetpack Compose (Material 3), hỗ trợ `minSdk 26` (Android 8.0+) tới `targetSdk 35` (Android 15), tích hợp `AlarmManager` và Widget màn hình chính.
- **Nền tảng đám mây & Đồng bộ:** Google Cloud Starter Tier (`galvanized-agility-73zd3`) gồm Firebase Authentication, Cloud Firestore (`workhub-db`), Cloud Run (`workhub-auth`), kết hợp tùy chọn sao lưu JSON/Markdown lên Google Drive (`My Drive/WorkHub/`).

---

## 2. Yêu cầu Chức năng (Functional Requirements)

| Mã | Nhóm tính năng | Mô tả chi tiết | Nền tảng |
| :--- | :--- | :--- | :--- |
| **FR-01** | **Quản trị đa dự án & Việc cá nhân** | Tạo, sửa, xóa mềm (tombstone), đổi màu nhận diện, phân loại (`Dự án` / `Cá nhân`), đổi trạng thái (`Đang chạy`, `Tạm dừng`, `Hoàn thành`, `Lưu trữ`). | Windows, Android |
| **FR-02** | **Cột mốc & Biên bản họp dự án** | Quản lý danh sách cột mốc (`Milestones`) kèm đếm ngược ngày đến hạn; lưu biên bản họp (`Meeting Notes`) theo ngày gắn trực tiếp vào từng dự án. | Windows, Android |
| **FR-03** | **Quản lý công việc & Checklist con** | Tạo/sửa công việc với tiêu đề, ghi chú, mức ưu tiên (`Khẩn cấp`, `Cao`, `Trung bình`, `Thấp`), trạng thái (`Chưa làm`, `Đang làm`, `Đang vướng`, `Hoàn thành`), thanh tiến độ `0–100%`, checklist con (`Subtasks`) và đính kèm liên kết tài liệu (`https://...`). | Windows, Android |
| **FR-04** | **Hộp thư đến (Quick Inbox)** | Thanh nhập siêu tốc 1 dòng để lưu ngay việc phát sinh vào `Inbox` (`isInbox = true`) mà không cần chọn dự án/ngày ngay, xử lý phân loại sau. | Windows, Android |
| **FR-05** | **Quỹ giờ hàng ngày & Cảnh báo quá tải** | Cho phép cấu hình quỹ giờ làm việc mỗi ngày (mặc định 480 phút = 8h) và thời lượng dự kiến từng đầu việc; hiển thị thanh tải trọng và cảnh báo đỏ khi tổng giờ dự kiến vượt quỹ giờ. | Windows, Android |
| **FR-06** | **Cập nhật thực trạng & Dời lịch thông minh** | Dời lịch nhanh (`Ngày mai`, `+3 ngày`, `+1 tuần` hoặc chọn ngày) kèm nhập lý do; hệ thống tự động lưu vết toàn bộ lịch sử dời lịch (`rescheduleHistory`). | Windows, Android |
| **FR-07** | **Công việc lặp lại (Recurring Tasks)** | Hỗ trợ chu kỳ `Hàng ngày`, `Hàng tuần`, `Hàng tháng`; khi đánh dấu hoàn thành, hệ thống tự động sinh bản ghi mới cho kỳ kế tiếp và reset tiến độ/checklist. | Windows, Android |
| **FR-08** | **Đa góc nhìn quy hoạch & Ma trận Eisenhower** | Chuyển đổi linh hoạt giữa 4 chế độ xem: **Danh sách** (có tìm kiếm, lọc trạng thái/dự án/`#tag`), **Bảng Kanban 4 cột**, **Ma trận Eisenhower 4 ô**, và **Lịch tuần 7 ngày (Weekly Planner + Time Blocking)**. | Windows, Android |
| **FR-09** | **Bộ đếm tập trung Pomodoro & Đo giờ thực tế** | Bấm giờ đếm ngược Pomodoro (mặc định 25 phút) trực tiếp trên từng công việc; khi chốt phiên tự động cộng dồn phút thực tế (`actualMinutes`) vào công việc và dự án. | Windows, Android |
| **FR-10** | **Nghi thức Chốt ngày & Nhật ký Markdown** | Tổng hợp tự động các việc đã xong/đang vướng/kế hoạch ngày mai vào nhật ký 3 phần (`Nội dung đã thực hiện`, `Thực trạng & Vướng mắc`, `Kế hoạch & Lịch ngày mai`) theo chuẩn YAML frontmatter + Markdown (`YYYY-MM-DD.md`). | Windows, Android |
| **FR-11** | **Thống kê, Điểm nghẽn & Báo cáo tuần** | Màn hình Dashboard với 4 thẻ KPI, biểu đồ tròn Donut phân bổ trạng thái, thanh tiến độ từng dự án, cảnh báo việc dời lịch nhiều lần, và xuất/chia sẻ **Báo cáo Tổng kết tuần** định dạng Markdown. | Windows, Android |
| **FR-12** | **Thông báo tức thời & Widget màn hình chính** | - **Windows:** Thông báo Toast nhắc kế hoạch sáng, chốt ngày tối, và nhắc riêng từng đầu việc.<br>- **Android:** `AlarmManager.setExactAndAllowWhileIdle` + `BootReceiver` báo thức chính xác cho chốt ngày và từng đầu việc + **Home Screen Widget** (`WorkHubWidgetProvider`). | Windows, Android |

---

## 3. Yêu cầu Phi Chức năng (Non-Functional Requirements)

| Mã | Loại | Yêu cầu cụ thể |
| :--- | :--- | :--- |
| **NFR-01** | **Cloud-First & Độ tin cậy** | **Cloud Firestore (`workhub-db`) là nguồn dữ liệu chuẩn duy nhất (Single Source of Truth)**. Mọi thao tác đọc/ghi ưu tiên trực tiếp trên Cloud (tự làm mới khi mở app, khi focus/resume và mỗi 15 giây). Bộ nhớ cục bộ chỉ đóng vai trò **Read-Through Cache & Offline Fallback Queue** (`pending-sync.flag`) để tự đẩy bù khi có mạng trở lại. |
| **NFR-02** | **Tính nhất quán đồng bộ (Conflict-Free)** | Sử dụng thuật toán **Last-Write-Wins (LWW)** theo dấu thời gian UTC ISO-8601 ở cấp từng bản ghi (`Project`, `TaskItem`, `DailyLog`) và gộp tập hợp lịch sử dời lịch, không làm mất dữ liệu khi sửa song song. |
| **NFR-03** | **Bảo mật & Quyền riêng tư** | Toàn bộ dữ liệu Firestore được bảo vệ bởi Firebase Auth (`request.auth != null`) và quy tắc sở hữu nghiêm ngặt `request.auth.uid == userId`, kiểm tra schema và giới hạn kích thước document chống DoS. |
| **NFR-04** | **Trải nghiệm giao diện (UI/UX)** | Hỗ trợ **Light Mode** mặc định và **Dark Mode**; giao diện Android sử dụng `FlowRow` và `IntrinsicSize.Min` tránh vỡ/ép chữ trên màn hình nhỏ (`360dp`). |
| **NFR-05** | **Chi phí vận hành** | Toàn bộ hạ tầng Google Cloud (Firebase Auth, Firestore `workhub-db`, Cloud Run `workhub-auth`) vận hành trên gói miễn phí **Starter Tier** (`freeTier: true`, không phát sinh chi phí cho nhu cầu cá nhân). |
