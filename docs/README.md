# Bộ Tài liệu Kỹ thuật Chuẩn — Hệ thống WorkHub v4.0.0 (ClickUp Suite)

Tài liệu này mô tả toàn diện hệ thống **WorkHub v4.0.0** (Ứng dụng quy hoạch, giám sát, quản lý đa dự án, công việc cá nhân & nhật ký hàng ngày đa nền tảng **Windows Desktop + Android**, tích hợp đầy đủ bộ tính năng **ClickUp** gồm *Spaces/Lists, Đa góc nhìn Table/Gantt/Calendar/Kanban/Eisenhower/Weekly, Phụ thuộc công việc, Trường tùy chỉnh Custom Fields, Mục tiêu OKRs, Kho tài liệu Docs/Wiki, Sprints & Story Points, Quy tắc tự động hóa Automations, Mẫu công việc Templates, Bình luận & Timesheet*, hoạt động theo kiến trúc **Cloud-First** lấy **Google Cloud Firestore `workhub-db`** làm nguồn dữ liệu chuẩn duy nhất).

| STT | Tên tài liệu | Chuẩn tham chiếu | Nội dung chính |
| :--- | :--- | :--- | :--- |
| 01 | [01_SRS_Yeu_Cau_Phan_Mem.md](./01_SRS_Yeu_Cau_Phan_Mem.md) | ISO/IEC/IEEE 29148 (IEEE 830) | Mục tiêu, phạm vi, yêu cầu chức năng (FR-01 → FR-12 + ClickUp Suite v4.0), yêu cầu phi chức năng (NFR) |
| 02 | [02_SAD_Kien_Truc_He_Thong.md](./02_SAD_Kien_Truc_He_Thong.md) | ISO/IEC/IEEE 42010 | Kiến trúc tổng thể Cloud-First, luồng đồng bộ & bộ nhớ đệm offline, luồng xác thực Auth Relay, cơ chế thông báo |
| 03 | [03_Database_Schema_Va_Sync.md](./03_Database_Schema_Va_Sync.md) | Data Dictionary & Sync Spec | Từ điển dữ liệu (`Space`, `Project`, `TaskItem`, `Goal`, `DocPage`, `Sprint`, `AutomationRule`, `TaskTemplate`, `CustomFieldDef`, `TimeEntry`, `DailyLog`), cấu trúc Firestore & thuật toán LWW |
| 04 | [04_Security_Va_Privacy.md](./04_Security_Va_Privacy.md) | OWASP MASVS / Cloud Security | Mô hình bảo mật, phân tích `firestore.rules` (5/5), bảo vệ token & cô lập dữ liệu người dùng |
| 05 | [05_Test_Plan_Va_QA.md](./05_Test_Plan_Va_QA.md) | ISO/IEC/IEEE 29119 (IEEE 829) | Chiến lược kiểm thử, ma trận Test Case, kết quả kiểm thử tự động & build |
| 06 | [06_Deployment_CI_CD_Va_Van_Hanh.md](./06_Deployment_CI_CD_Va_Van_Hanh.md) | DevOps Runbook | Hạ tầng Google Cloud (`galvanized-agility-73zd3`), Cloud Run `workhub-auth`, GitHub Actions CI/CD |
| 07 | [07_User_Guide_Huong_Dan_Su_Dung.md](./07_User_Guide_Huong_Dan_Su_Dung.md) | End-User Manual | Hướng dẫn cài đặt, đăng nhập, quy trình Sáng–Ngày–Tối–Tuần, ClickUp Hub và Widget Android |
| 08 | [GOOGLE_DRIVE_SETUP.md](./GOOGLE_DRIVE_SETUP.md) | Integration Guide | Hướng dẫn kết nối Google Drive (tùy chọn bổ sung nếu dùng chế độ Drive API) |

---

## Thông tin phiên bản & Kho lưu trữ
- **Phiên bản hệ thống hiện tại:** `v4.0.0` (Windows Desktop `workhub-desktop@4.0.0` & Android `versionCode=8 / 4.0.0`)
- **Kho mã nguồn GitHub:** https://github.com/FlexibleC/work-hub
- **Dự án Google Cloud:** `galvanized-agility-73zd3` (Region: `asia-southeast1`, Starter Tier)
- **Dịch vụ xác thực HTTPS (Cloud Run):** https://workhub-auth-1009756038728.asia-southeast1.run.app
- **Cơ sở dữ liệu Cloud Firestore:** `workhub-db`
