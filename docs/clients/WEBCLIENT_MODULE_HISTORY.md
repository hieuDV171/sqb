# Bản đồ nghiệp vụ trong lộ trình Webclient ban đầu

Các tên thư mục và số phase dưới đây thuộc lộ trình ban đầu. [Quy ước Webclient hiện hành](../../webclient/src/features/README.md)

```
src/features/
├── auth/           # Module 1 & 2: Xác thực, Đăng nhập, OTP, 2FA, Thiết bị (Phase 1)
├── profile/        # Module 3, 5, 6, 7: Hồ sơ cá nhân, Bạn bè, Follow, Block (Phase 2)
├── feed/           # Module 4, 8, 9, 10, 14: Bảng tin, Bài viết, Bình luận, Tương tác (Phase 3)
├── session/        # Module 15: Đề xuất câu hỏi sinh viên & Lịch sử nộp (Phase 4)
├── lecturer/       # Module 16: Workspace duyệt đề xuất câu hỏi của Giảng viên (Phase 5)
├── practice/       # Module 17: Luyện tập trắc nghiệm & Tương tác câu hỏi (Phase 6)
├── chat/           # Module 11: Realtime STOMP WebSocket Chat 1-1 & Nhóm (Phase 7)
├── gamification/   # Module 18, 19, 23: BXH, XP/Level, Shop Avatar Frames, Dự đoán (Phase 8)
├── exam/           # Module 21, 22: Sinh đề thi, Xuất đề thi PDF/Excel (Phase 9)
├── notification/   # Module 12: Realtime STOMP Push Notifications (Phase 10)
├── search/         # Module 13: Tìm kiếm toàn cục đa thực thể (Phase 10)
├── report/         # Gửi và xử lý báo cáo vi phạm
└── admin/          # Quản trị tài khoản, học vụ và hệ thống
```
