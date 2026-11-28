# 📦 SQB Webclient Features Architecture (Domain-Driven Modules)

## Ranh giới giữa route và nghiệp vụ

- `src/pages/` ghép màn hình theo route. Trang đọc URL, xử lý chuyển hướng và điều hướng, rồi ghép các thành phần của feature vào khung màn hình.
- `src/features/<nghiệp vụ>/` sở hữu UI nghiệp vụ trong `components/`, truy vấn và điều phối dữ liệu trong `hooks/`, lời gọi backend trong `services/` và kiểu dữ liệu trong `types/`. Đặt state riêng cạnh nơi sử dụng và thêm thư mục con theo nhu cầu của module.
- `src/api/`, `src/components/ui/` và `src/lib/` cung cấp hạ tầng dùng chung. Feature dùng các thành phần này và có thể dùng chức năng của feature khác. Giữ hướng phụ thuộc từ `pages/` xuống `features/`. Bên trong feature, import trực tiếp từ tệp sở hữu mã để tránh vòng qua tệp tái xuất.

Bảng tin là module mẫu. [Route Bảng tin](../pages/feed/FeedPage.tsx) giữ liên kết cũ và ghép [dòng hoạt động](feed/components/FeedTimeline.tsx). [Route chi tiết bài viết](../pages/feed/PostDetailPage.tsx) xử lý tham số URL và điều hướng. [Nội dung chi tiết](feed/components/PostDetail.tsx) quản lý truy vấn và trạng thái hiển thị. Hai route có loader riêng trong [routeModules.ts](../components/routing/routeModules.ts).

Chat dùng chung [trang tin nhắn](../pages/chat/MessagesPage.tsx) cho `/messages` và `/messages/:conversationId`. Trang truyền ID hội thoại và các thao tác điều hướng vào [ChatInbox](chat/components/ChatInbox.tsx). Hook và store dùng chung [khóa query](chat/chatQueryKeys.ts), còn [index.ts](chat/index.ts) xuất các điểm tích hợp cho phần còn lại của ứng dụng.

[Bảng xếp hạng](../pages/leaderboard/LeaderboardPage.tsx) và [Cửa hàng](../pages/shop/ShopPage.tsx) dùng chung [điều hướng Gamification](../pages/gamification/GamificationRoute.tsx) để đọc tab và xử lý liên kết cũ. [GamificationHub](gamification/components/GamificationHub.tsx) ghép các tab với dữ liệu từ feature. [Store điểm danh](gamification/stores/useCheckInModalStore.ts) giữ trạng thái mở hộp thoại. [Store thông báo chưa đọc](notification/stores/useNotificationUnreadStore.ts) cấp số đếm cho Header và đọc được dữ liệu dưới khóa lưu trữ cũ.

[Trang Thông báo](../pages/notification/NotificationsPage.tsx) ghép [hộp thư thông báo](notification/components/NotificationInbox.tsx) vào route. Hộp thư và [menu Header](notification/components/NotificationDropdown.tsx) dùng chung [hooks của Notification](notification/hooks/useNotification.ts) để tải danh sách và đánh dấu đã đọc. AppLayout đăng ký sự kiện STOMP cho cả hai giao diện.

[Đăng nhập](../pages/auth/LoginPage.tsx) và [Thiết lập tài khoản](../pages/auth/AccountSetupPage.tsx) ghép màn hình từ Auth. Feature sở hữu [đăng nhập và đăng xuất](auth/hooks/useAuth.ts), [khôi phục phiên](auth/hooks/useSessionBootstrap.ts), [xoay token](auth/services/accessSession.ts) và nghiệp vụ thiết bị. [AuthSessionGate](../components/routing/AuthSessionGate.tsx) hiển thị trạng thái khởi động và tải trước route sau khi phiên hợp lệ. [App](../App.tsx) lắp các guard vào cây route, còn [cấu hình HTTP](../api/requestConfig.ts) cung cấp URL và header chung cho REST và STOMP.

[Trang hồ sơ](../pages/profile/ProfilePage.tsx) đọc ID, chọn hồ sơ cá nhân hay hồ sơ người khác và quản lý vị trí cuộn. [ProfileScreen](profile/components/ProfileScreen.tsx) tải và ghép nội dung từ [service Profile](profile/services/userService.ts).

[Trang kho luyện tập](../pages/practice/PracticeCatalogPage.tsx) quản lý bộ lọc trong URL. [Trang làm bài](../pages/practice/PracticeWorkspacePage.tsx) đọc phiên, câu hỏi được liên kết và trạng thái thảo luận, rồi tính đường quay về kho. [PracticeCatalog](practice/components/PracticeCatalog.tsx) tải danh sách bộ câu hỏi. [PracticeWorkspace](practice/components/PracticeWorkspace.tsx) tải câu hỏi, gửi đáp án và hiển thị tiến độ từ dữ liệu Practice.

[Trang phiên nộp](../pages/session/SessionsPage.tsx) chọn chế độ danh sách hoặc đề xuất theo URL. [SessionContent](session/components/SessionContent.tsx) quản lý bộ lọc, danh sách, các hộp thoại và ghép biểu mẫu đề xuất. [Trang chi tiết phiên](../pages/session/SubmissionDetailPage.tsx) đọc ID và điều hướng, còn [SubmissionDetail](session/components/SubmissionDetail.tsx) tải dữ liệu phiên và điều phối các thao tác trên phiên.

[Trang hàng đợi giảng viên](../pages/lecturer/PendingReviewsPage.tsx) đọc bộ lọc và con trỏ từ URL, rồi truyền vào [PendingReviews](lecturer/components/PendingReviews.tsx). [Trang duyệt phiên](../pages/lecturer/ReviewWorkspacePage.tsx) đọc ID phiên và giữ ngữ cảnh hàng đợi khi quay về. [ReviewWorkspace](lecturer/components/ReviewWorkspace.tsx) tải chi tiết, hiển thị tiến độ và điều phối phê duyệt, từ chối, chỉnh sửa và chốt phiên.

[Trang quản lý đề thi](../pages/lecturer/LecturerExamsPage.tsx) đọc lớp được chọn từ URL và xóa tham số này khi đóng biểu mẫu. [ExamWorkspace](exam/components/ExamWorkspace.tsx) tải và lọc danh sách đề, rồi điều phối tạo đề, xem chi tiết và xuất tệp.

[Trang tìm kiếm](../pages/search/SearchPage.tsx) đọc và cập nhật `q` và `type` trong URL. [SearchResults](search/components/SearchResults.tsx) tải kết quả theo tab, phân trang và xác nhận lượt tìm khi người dùng mở kết quả. [Kết quả nhanh trên Header](search/components/GlobalSearchModal.tsx) dùng cùng quy tắc liên kết đến hồ sơ, bài viết, câu hỏi và phiên. [Liên kết kết quả](search/searchResult.ts)

[Các route quản trị](../pages/admin/) ghép màn quản lý tài khoản, huy hiệu, học vụ, báo cáo và đồng bộ bảng xếp hạng. Tạo tài khoản, nhập Excel và cấp lại mật khẩu thuộc [AdminUserManagement](admin/components/AdminUserManagement.tsx) và [service Admin](admin/services/adminService.ts). [Cổng hostname](../components/routing/AdminHostRoute.tsx) và [guard theo vai trò](../components/routing/RoleGuard.tsx) bảo vệ các điểm vào route.

[Trang danh sách báo cáo](../pages/admin/AdminReportsPage.tsx) và [trang chi tiết](../pages/admin/AdminReportDetailPage.tsx) đọc bộ lọc và ID từ URL để giữ ngữ cảnh khi điều hướng. `features/report` sở hữu [biểu mẫu gửi báo cáo](report/components/ReportModal.tsx), [danh sách quản trị](report/components/AdminReportQueue.tsx) và [màn xem bằng chứng, lưu quyết định](report/components/AdminReportReview.tsx).

[Trang danh sách lớp](../pages/lecturer/CourseClassesPage.tsx) giữ bộ lọc học kỳ trong URL. [Trang chi tiết lớp](../pages/lecturer/CourseClassDetailPage.tsx) đọc ID và giữ đường quay lại danh sách. [CourseClassList](course-class/components/CourseClassList.tsx) quản lý danh sách và tạo lớp, còn [CourseClassDetail](course-class/components/CourseClassDetail.tsx) tải chi tiết, lọc sinh viên và mở hộp thoại ghi danh.

[Trang Bạn bè](../pages/friends/FriendsPage.tsx) giữ tab trong URL và điều hướng đến hội thoại. [FriendsHub](friends/components/FriendsHub.tsx) quản lý danh sách, nhận, từ chối và rút lời mời. Hồ sơ gửi lời mời qua [hook kết bạn](friends/hooks/useProfileFriendship.ts), còn Chat đọc cùng [danh sách bạn bè](friends/hooks/useFriendLists.ts) để chọn người nhắn tin.

[Phần đầu hồ sơ](profile/components/ProfileHeader.tsx) ghép thao tác theo dõi ở `/users/:userId` và mở [hộp thoại danh sách](follow/components/FollowListModal.tsx) ở `/profile`. `features/follow` sở hữu API, phân trang, thao tác theo dõi và đồng bộ số đếm hồ sơ với hai danh sách.

[Phần đầu hồ sơ](profile/components/ProfileHeader.tsx) mở [hộp thoại xác nhận chặn](block/components/BlockUserModal.tsx) và quay về Bảng tin khi chặn thành công. [Trang danh sách chặn](../pages/profile/BlockedUsersPage.tsx) ghép [màn quản lý chặn](block/components/BlockedUsers.tsx) tại `/blocked-users`. `features/block` sở hữu API, phân trang và đồng bộ dữ liệu sau khi chặn hoặc bỏ chặn.

## Bản đồ nghiệp vụ trong lộ trình ban đầu

Danh sách dưới đây mô tả phạm vi nghiệp vụ theo phase. Cấu trúc hiện hành được xác định theo mã nguồn. Các API được mô tả trong [Swagger UI](https://hieudv.id.vn/api/v1/docs).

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
