# 04. Tài liệu Bảo mật & Quyền riêng tư (Security & Privacy)
**Hệ thống:** WorkHub v3.0.0  
**Tham chiếu:** [firestore.rules](file:///home/antigravity/work-hub/firestore.rules)

---

## 1. Mô hình Bảo mật Tổng thể
1. **Xác thực người dùng (Authentication):** Sử dụng **Firebase Authentication (Google Sign-In)** thông qua trang HTTPS chính thức `https://workhub-auth-1009756038728.asia-southeast1.run.app` (Cloud Run). Không tự quản lý mật khẩu hay lưu thông tin nhạy cảm dạng mật khẩu.
2. **Cô lập dữ liệu theo chủ sở hữu (Per-User Isolation):** Mọi dữ liệu trên Cloud Firestore đều nằm dưới nhánh `users/{userId}/...` và chỉ người dùng có `request.auth.uid == userId` mới được phép đọc, ghi hoặc xóa.
3. **Mặc định từ chối (Default Deny):** Mọi đường dẫn khác ngoài 2 collection được khai báo tường minh trong `firestore.rules` đều bị chặn hoàn toàn.

---

## 2. Quy tắc Bảo mật Firestore (`firestore.rules`)

Tệp [firestore.rules](file:///home/antigravity/work-hub/firestore.rules) đã được kiểm toán bảo mật độc lập và đạt điểm **5/5** với các lớp kiểm soát sau:

| Lớp bảo vệ | Chi tiết thực thi trong `firestore.rules` |
| :--- | :--- |
| **Xác thực bắt buộc** | `isAuthenticated()` kiểm tra `request.auth != null` trên mọi thao tác `get`, `list`, `create`, `update`, `delete`. |
| **Kiểm tra chủ sở hữu** | `isOwner(userId)` yêu cầu `request.auth.uid == userId` cho cả thao tác đọc lẻ (`get`), truy vấn danh sách (`list`), sửa và xóa. |
| **Khóa trường bất biến** | `areImmutableFieldsUnchanged(['ownerUid'])` (và `'date'` với `daily_logs`) ngăn chặn việc thay đổi chủ sở hữu hoặc ngày của bản ghi sau khi tạo. |
| **Ràng buộc Schema nghiêm ngặt** | Kiểm tra chính xác cả `keys().hasAll(...)` và `keys().hasOnly(...)` để chặn chèn trường lạ hoặc leo thang đặc quyền. |
| **Ràng buộc định dạng & chống DoS 1MB** | Kiểm tra kiểu dữ liệu (`is string`, `is int`), định dạng ngày `^[0-9]{4}-[0-9]{2}-[0-9]{2}$`, `docId == 'main'`, và giới hạn kích thước (`payloadJson.size() <= 500000`, các trường nhật ký `<= 20000` ký tự). |

> **Lưu ý nguyên mẫu (Prototype Notice):** Bộ quy tắc hiện tại được thiết kế cho mô hình dữ liệu cá nhân (1 chủ sở hữu trên mỗi cây `users/{userId}`). Nếu trong tương lai mở rộng tính năng chia sẻ dự án cho nhiều người dùng cùng chỉnh sửa, cần bổ sung kiểm tra danh sách thành viên (`memberIds`) và kiểm toán lại quy tắc trước khi phát hành.

---

## 3. Bảo mật Token & Giao tiếp Mạng
- **HTTPS/TLS:** Mọi kết nối tới `workhub-auth-1009756038728.asia-southeast1.run.app`, `securetoken.googleapis.com`, và `firestore.googleapis.com` đều bắt buộc sử dụng HTTPS.
- **Lưu trữ phiên cục bộ:**
  - Android: `cloud-session.json` nằm trong vùng nhớ riêng tư của ứng dụng (`context.filesDir`, không cho ứng dụng khác đọc trên Android không root).
  - Windows: `cloud-session.json` nằm trong thư mục dữ liệu người dùng Windows (`app.getPath('userData')`).
- **Tích hợp Google Drive (tùy chọn):** Nếu dùng chế độ Drive API, sử dụng phạm vi tối thiểu `https://www.googleapis.com/auth/drive.file` (chỉ truy cập thư mục `WorkHub/` do chính ứng dụng tạo, không đọc được các tệp riêng tư khác trên Drive).
