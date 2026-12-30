# 07. Hướng dẫn Sử dụng Hệ thống WorkHub (User Guide — v3.0.0)

Chào mừng bạn đến với **WorkHub v3.0.0** — trợ lý quy hoạch công việc đa dự án, việc cá nhân và nhật ký hàng ngày đồng bộ giữa **Windows** và **Android**.

---

## 1. Cài đặt & Kết nối Lần đầu

### 1.1 Trên điện thoại Android
1. Mở Google Drive → thư mục `My Drive/WorkHub/releases/` → tải và cài đặt tệp **`app-debug.apk`** (nếu máy hỏi quyền cài đặt từ nguồn không xác định, hãy cho phép).
2. Mở ứng dụng **WorkHub** → cấp quyền **Thông báo (Notifications)** để nhận nhắc việc đúng giờ.
3. Vào tab **Thiết lập** → chạm **Đăng nhập Google (Google Cloud)** → chọn tài khoản Google cá nhân của bạn trên Chrome → chạm **Mở lại ứng dụng WorkHub** (nếu máy hỏi).
4. *(Khuyên dùng)* Nhấn giữ màn hình chính điện thoại → **Widget → WorkHub** để ghim danh sách việc hôm nay ra màn hình chính.

### 1.2 Trên máy tính Windows
1. Tải bộ cài `.exe` mới nhất từ mục **Actions → Artifacts (`workhub-windows-installer`)** trên GitHub: https://github.com/FlexibleC/work-hub/actions.
2. Cài đặt và mở **WorkHub**.
3. Vào tab **Thiết lập & Cloud** → nhấn **Đăng nhập Google (Google Cloud)** với **cùng tài khoản Google** đã đăng nhập trên điện thoại.
4. Bật tùy chọn **Tự động khởi chạy ngầm cùng Windows** để ứng dụng luôn chạy ở khay hệ thống và gửi thông báo đúng giờ.

---

## 2. Quy trình Làm việc Hiệu quả Mỗi ngày với WorkHub

### Bước 1: Buổi sáng — Ghi nhận & Cân đối quỹ giờ (`08:30`)
- Khi có việc phát sinh bất chợt, gõ 1 dòng vào thanh **Inbox** ở đầu màn hình để lưu ngay không làm gián đoạn việc đang làm.
- Chuyển sang tab **Công việc & Quy hoạch**:
  - Phân loại việc từ `Inbox` vào đúng **Dự án** hoặc **Công việc cá nhân**.
  - Gắn **Thời lượng dự kiến** (ví dụ 30p, 60p) và **Khung giờ (`HH:mm`)**.
  - Theo dõi thanh **Quỹ giờ hôm nay** (mặc định 8h): nếu báo đỏ **Quá tải**, hãy dùng **Ma trận 4 ô (Eisenhower)** hoặc **Lịch tuần** để dời bớt việc ít quan trọng sang ngày khác.

### Bước 2: Trong ngày — Tập trung & Cập nhật tiến độ
- Bấm nút **Pomodoro / Tập trung** ngay trên đầu việc bạn đang xử lý; khi kết thúc phiên, bấm **Chốt** để hệ thống tự động cộng phút làm việc thực tế vào công việc và dự án.
- Kéo thanh **Tiến độ (%)**, tích hoàn thành các mục **Checklist con**, hoặc chuyển cột trên **Bảng Kanban** (*Chưa làm → Đang làm → Đang vướng → Hoàn thành*).
- Nếu có cuộc họp dự án, vào tab **Dự án → Mốc & Họp** để cập nhật **Cột mốc bàn giao (Milestones)** và lưu **Biên bản họp**.

### Bước 3: Cuối ngày — Nghi thức Chốt ngày & Nhật ký (`17:30`)
- Chạm vào thông báo nhắc cuối ngày trên Android hoặc Windows để mở thẳng màn hình **Chốt ngày**.
- Với các việc chưa xong: cập nhật `% tiến độ`, ghi chú vướng mắc, hoặc bấm **Dời lịch** (`Ngày mai`, `+3 ngày`, `+1 tuần`) kèm **Lý do dời lịch**.
- Bấm **Tổng hợp tự động** để hệ thống điền sẵn việc đã làm, việc đang vướng và kế hoạch ngày mai vào mẫu nhật ký `YYYY-MM-DD.md`, chỉnh sửa thêm nếu cần rồi bấm **Lưu nhật ký**.

### Bước 4: Cuối tuần — Tổng kết & Báo cáo
- Vào tab **Thống kê** → bấm biểu tượng **Báo cáo tuần** (`.md`) để xem tổng kết tỷ lệ hoàn thành, giờ thực tế từng dự án và các đầu việc hay bị dời lịch → bấm **Sao chép / Chia sẻ / Xuất file `.md`** chỉ với 1 chạm.
