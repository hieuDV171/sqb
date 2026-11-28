# 📦 SQB Webclient Features Architecture (Domain-Driven Modules)

## Ranh giới giữa route và nghiệp vụ

- `src/pages/` ghép màn hình theo route. Trang đọc URL, xử lý chuyển hướng và điều hướng, rồi ghép các thành phần của feature vào khung màn hình.
- `src/features/<nghiệp vụ>/` sở hữu UI nghiệp vụ trong `components/`, truy vấn và điều phối dữ liệu trong `hooks/`, lời gọi backend trong `services/` và kiểu dữ liệu trong `types/`. Đặt state riêng cạnh nơi sử dụng và thêm thư mục con theo nhu cầu của module.
- `src/api/`, `src/components/ui/` và `src/lib/` cung cấp hạ tầng dùng chung. Feature dùng các thành phần này và có thể dùng chức năng của feature khác. Giữ hướng phụ thuộc từ `pages/` xuống `features/`. Bên trong feature, import trực tiếp từ tệp sở hữu mã để tránh vòng qua tệp tái xuất.
- Dùng feature cấp cao khi nghiệp vụ có luồng độc lập hoặc được nhiều khu vực ứng dụng dùng. Gom thao tác gắn với cùng một luồng vào thư mục con của feature sở hữu. Đặt UI dùng chung như hàng kết nối và ảnh đại diện có khung trong `src/components/common/`.

Bảng tin là module mẫu. [Route Bảng tin](../pages/feed/FeedPage.tsx) giữ liên kết cũ và ghép [dòng hoạt động](feed/components/FeedTimeline.tsx). [Route chi tiết bài viết](../pages/feed/PostDetailPage.tsx) xử lý tham số URL và điều hướng. [Nội dung chi tiết](feed/components/PostDetail.tsx) quản lý truy vấn và trạng thái hiển thị. Hai route có loader riêng trong [routeModules.ts](../components/routing/routeModules.ts).

Chat dùng chung [trang tin nhắn](../pages/chat/MessagesPage.tsx) cho `/messages` và `/messages/:conversationId`. Trang truyền ID hội thoại và các thao tác điều hướng vào [ChatInbox](chat/components/ChatInbox.tsx). Hook và store dùng chung [khóa query](chat/chatQueryKeys.ts). [AppLayout](../layouts/AppLayout.tsx) import trực tiếp hook realtime và cửa sổ Chat nổi.

[Bảng xếp hạng](../pages/leaderboard/LeaderboardPage.tsx) và [Cửa hàng](../pages/shop/ShopPage.tsx) dùng chung [điều hướng Gamification](../pages/gamification/GamificationRoute.tsx) để đọc tab và xử lý liên kết cũ. [GamificationHub](gamification/components/GamificationHub.tsx) ghép các tab với dữ liệu từ feature. [Store điểm danh](gamification/stores/useCheckInModalStore.ts) giữ trạng thái mở hộp thoại.

[Trang Thông báo](../pages/notification/NotificationsPage.tsx) ghép [hộp thư thông báo](notification/components/NotificationInbox.tsx) vào route. Hộp thư và [menu Header](notification/components/NotificationDropdown.tsx) dùng chung [hooks của Notification](notification/hooks/useNotification.ts) để tải danh sách và đánh dấu đã đọc. AppLayout đăng ký sự kiện STOMP cho cả hai giao diện. [Store thông báo chưa đọc](notification/stores/useNotificationUnreadStore.ts) cấp số đếm cho Header và đọc được dữ liệu dưới khóa lưu trữ cũ.

[Đăng nhập](../pages/auth/LoginPage.tsx), [Thiết lập tài khoản](../pages/auth/AccountSetupPage.tsx) và [Cài đặt tài khoản](../pages/settings/AccountSettingsPage.tsx) ghép màn hình từ Auth. Feature sở hữu [đăng nhập và đăng xuất](auth/hooks/useAuth.ts), [khôi phục phiên](auth/hooks/useSessionBootstrap.ts), [xoay token](auth/services/accessSession.ts), nghiệp vụ thiết bị, xác thực email và quản lý yêu cầu xóa tài khoản. [AuthSessionGate](../components/routing/AuthSessionGate.tsx) hiển thị trạng thái khởi động và tải trước route sau khi phiên hợp lệ. [App](../App.tsx) lắp các guard vào cây route, còn [cấu hình HTTP](../api/requestConfig.ts) cung cấp URL và header chung cho REST và STOMP.

[Trang hồ sơ](../pages/profile/ProfilePage.tsx) đọc ID, chọn hồ sơ cá nhân hay hồ sơ người khác và quản lý vị trí cuộn. [ProfileScreen](profile/components/ProfileScreen.tsx) tải và ghép nội dung từ [service Profile](profile/services/userService.ts).

[Trang kho luyện tập](../pages/practice/PracticeCatalogPage.tsx) quản lý bộ lọc trong URL. [Trang làm bài](../pages/practice/PracticeWorkspacePage.tsx) đọc phiên, câu hỏi được liên kết và trạng thái thảo luận, rồi tính đường quay về kho. [PracticeCatalog](practice/components/PracticeCatalog.tsx) tải danh sách bộ câu hỏi. [PracticeWorkspace](practice/components/PracticeWorkspace.tsx) tải câu hỏi, gửi đáp án và hiển thị tiến độ từ dữ liệu Practice.

[Trang phiên nộp](../pages/session/SessionsPage.tsx) chọn chế độ danh sách hoặc đề xuất theo URL. [SessionContent](session/components/SessionContent.tsx) quản lý bộ lọc, danh sách, các hộp thoại và ghép biểu mẫu đề xuất. [Trang chi tiết phiên](../pages/session/SubmissionDetailPage.tsx) đọc ID và điều hướng, còn [SubmissionDetail](session/components/SubmissionDetail.tsx) tải dữ liệu phiên và điều phối các thao tác trên phiên.

[Trang hàng đợi giảng viên](../pages/lecturer/PendingReviewsPage.tsx) đọc bộ lọc và con trỏ từ URL, rồi truyền vào [PendingReviews](lecturer/components/PendingReviews.tsx). [Trang duyệt phiên](../pages/lecturer/ReviewWorkspacePage.tsx) đọc ID phiên và giữ ngữ cảnh hàng đợi khi quay về. [ReviewWorkspace](lecturer/components/ReviewWorkspace.tsx) tải chi tiết, hiển thị tiến độ và điều phối phê duyệt, từ chối, chỉnh sửa và chốt phiên.

[Trang ngân hàng câu hỏi giảng viên](../pages/lecturer/LecturerQuestionsPage.tsx) ghép khối xuất câu hỏi của Exam và [danh sách môn, chủ đề và lớp](lecturer/components/LecturerSubjectBank.tsx) của Lecturer.

[Trang quản lý đề thi](../pages/lecturer/LecturerExamsPage.tsx) đọc lớp được chọn từ URL và xóa tham số này khi đóng biểu mẫu. [ExamWorkspace](exam/components/ExamWorkspace.tsx) tải và lọc danh sách đề, rồi điều phối tạo đề, xem chi tiết và xuất tệp.

[Trang tìm kiếm](../pages/search/SearchPage.tsx) đọc và cập nhật `q` và `type` trong URL. [SearchResults](search/components/SearchResults.tsx) tải kết quả theo tab, phân trang và xác nhận lượt tìm khi người dùng mở kết quả. [Kết quả nhanh trên Header](search/components/GlobalSearchModal.tsx) dùng cùng quy tắc liên kết đến hồ sơ, bài viết, câu hỏi và phiên. [Liên kết kết quả](search/searchResult.ts)

[Các route quản trị](../pages/admin/) ghép màn quản lý tài khoản, huy hiệu, học vụ, báo cáo và đồng bộ bảng xếp hạng. Tạo tài khoản, nhập Excel và cấp lại mật khẩu thuộc [AdminUserManagement](admin/components/AdminUserManagement.tsx) và [service Admin](admin/services/adminService.ts). [Cổng hostname](../components/routing/AdminHostRoute.tsx) và [guard theo vai trò](../components/routing/RoleGuard.tsx) bảo vệ các điểm vào route.

[Trang danh sách báo cáo](../pages/admin/AdminReportsPage.tsx) và [trang chi tiết](../pages/admin/AdminReportDetailPage.tsx) đọc bộ lọc và ID từ URL để giữ ngữ cảnh khi điều hướng. `features/report` sở hữu [biểu mẫu gửi báo cáo](report/components/ReportModal.tsx), [danh sách quản trị](report/components/AdminReportQueue.tsx) và [màn xem bằng chứng, lưu quyết định](report/components/AdminReportReview.tsx).

[Trang danh sách lớp](../pages/lecturer/CourseClassesPage.tsx) giữ bộ lọc học kỳ trong URL. [Trang chi tiết lớp](../pages/lecturer/CourseClassDetailPage.tsx) đọc ID và giữ đường quay lại danh sách. [CourseClassList](course-class/components/CourseClassList.tsx) quản lý danh sách và tạo lớp, còn [CourseClassDetail](course-class/components/CourseClassDetail.tsx) tải chi tiết, lọc sinh viên và mở hộp thoại ghi danh. Exam, Lecturer và Admin dùng các [truy vấn lớp và giảng viên của Course Class](course-class/hooks/useCourseClasses.ts).

[Trang Bạn bè](../pages/friends/FriendsPage.tsx) giữ tab trong URL và điều hướng đến hội thoại. [FriendsHub](friends/components/FriendsHub.tsx) quản lý danh sách, nhận, từ chối và rút lời mời. Hồ sơ gửi lời mời qua [hook kết bạn](friends/hooks/useProfileFriendship.ts), còn Chat đọc cùng [danh sách bạn bè](friends/hooks/useFriendLists.ts) để chọn người nhắn tin.

[Phần đầu hồ sơ](profile/components/ProfileHeader.tsx) ghép thao tác theo dõi ở `/users/:userId` và mở [hộp thoại danh sách](profile/follow/components/FollowListModal.tsx) ở `/profile`. `features/profile/follow` sở hữu API, phân trang, thao tác theo dõi và đồng bộ số đếm hồ sơ với hai danh sách.

[Phần đầu hồ sơ](profile/components/ProfileHeader.tsx) mở [hộp thoại xác nhận chặn](profile/block/components/BlockUserModal.tsx) và quay về Bảng tin khi chặn thành công. [Trang danh sách chặn](../pages/profile/BlockedUsersPage.tsx) ghép [màn quản lý chặn](profile/block/components/BlockedUsers.tsx) tại `/blocked-users`. `features/profile/block` sở hữu API, phân trang và đồng bộ dữ liệu sau khi chặn hoặc bỏ chặn.

## Bản đồ feature hiện hành

| Feature | Phạm vi |
| --- | --- |
| `admin` | Quản trị tài khoản, cấu hình học vụ và vận hành hệ thống |
| `auth` | Xác thực, phiên, thiết bị và cài đặt tài khoản |
| `chat` | Hội thoại, tin nhắn, nhóm và realtime |
| `course-class` | Lớp học phần, truy vấn lớp và giảng viên, ghi danh |
| `exam` | Tạo đề, xem đề và xuất tệp |
| `feed` | Bảng tin, bài viết, bình luận và tương tác |
| `friends` | Bạn bè, lời mời và danh sách chọn người để nhắn tin |
| `gamification` | Điểm danh, thành tích, bảng xếp hạng và cửa hàng |
| `lecturer` | Duyệt câu hỏi đề xuất và ngân hàng câu hỏi của giảng viên |
| `notification` | Hộp thư thông báo, số chưa đọc và realtime |
| `practice` | Kho luyện tập, làm bài, tiến độ và tương tác câu hỏi |
| `profile` | Hồ sơ, theo dõi trong `follow/` và quyền riêng tư trong `block/` |
| `report` | Gửi báo cáo và xử lý báo cáo |
| `search` | Tìm kiếm đa thực thể |
| `session` | Đề xuất câu hỏi và lịch sử phiên nộp |

[Bản đồ theo phase trong lộ trình ban đầu](../../../docs/clients/WEBCLIENT_MODULE_HISTORY.md)
