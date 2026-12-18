# Rà soát phụ thuộc gói trước khi viết mục 4.1.2

## Kết quả sau tái cấu trúc ngày 18/12/2026

Tác giả đã chọn phương án toàn diện cho 18 mô-đun backend. [ADR-116](../ARCHITECTURE.md#adr-116-tổ-chức-lại-phụ-thuộc-giữa-18-mô-đun-backend) ghi nhận hướng phụ thuộc mới. Các mục từ “Phạm vi và cách đọc kết quả” trở xuống là bản đánh giá **trước** khi sửa. Liên kết trỏ tới mã hiện tại để tiện đối chiếu.

| Chỉ số từ mã Java chính | Trước | Sau |
| --- | ---: | ---: |
| Tệp Java | 641 | 647 |
| Gói Java | 146 | 155 |
| Cặp mô-đun có import hai chiều | 22 | 0 |
| Cặp gói có import hai chiều ngoài nội bộ `core.entity` | 3 | 0 |
| Cặp gói có import hai chiều trong `core.entity` | 17 | 17 |

Phần truy cập dữ liệu được tách khỏi `modules` thành `persistence` dùng chung. Vì vậy, các mô-đun còn chia sẻ mô hình và dữ liệu. Đồ thị không có chu trình ở cấp mô-đun, kể cả khi xét các phụ thuộc đi qua tầng dùng chung. Đã kiểm tra lại trên mã nguồn và các tham chiếu tên lớp trong 1.077 tệp lớp biên dịch.

### Các mô-đun có quan hệ trực tiếp sau khi tách tầng

Mỗi hàng liệt kê những mô-đun mà mã ở cột trái nhập trực tiếp. Bảng không tính `core`, `shared`, `persistence`, `infrastructure` hay `bootstrap` là mô-đun nghiệp vụ.

| Mô-đun | Phụ thuộc trực tiếp vào mô-đun khác |
| --- | --- |
| `activityfeed`, `ai`, `auth`, `device`, `media`, `notification`, `search` | Không có |
| `conversation`, `exam` | media |
| `badge`, `post` | activityfeed, media, notification |
| `user` | badge, media |
| `cosmetic` | user |
| `socialgraph` | badge, notification, user |
| `socialinteraction` | media, notification, user |
| `report` | media, notification, search, user |
| `gamification` | activityfeed, ai, badge, notification, search, user |
| `session` | activityfeed, ai, badge, gamification, media, notification, user |

### Đối chiếu nghiệp vụ

- [Điểm vào duyệt tự động](../backend/src/main/java/com/frozenheart/backend/modules/session/scheduler/AiAutomatedReviewScheduler.java) gọi [dịch vụ duyệt](../backend/src/main/java/com/frozenheart/backend/modules/session/service/impl/AutomatedSessionReview.java). Dịch vụ này và luồng giảng viên dùng [SessionCompletion](../backend/src/main/java/com/frozenheart/backend/modules/session/service/impl/SessionCompletion.java). Hai lý do thưởng vẫn là `AUTOMATED_SYSTEM_RESOLVE_BONUS` và `SESSION_RESOLVED_BONUS`.
- [SessionPredictionSettlement](../backend/src/main/java/com/frozenheart/backend/modules/gamification/service/SessionPredictionSettlement.java) giới hạn chức năng mà luồng chốt gọi sang trò chơi hóa. Không thay đổi luồng phát sự kiện đối sánh, câu lệnh truy vấn hoặc cấu trúc bảng.
- [Kiểm thử kiến trúc](../backend/src/test/java/com/frozenheart/backend/architecture/PackageDependencyTest.java) kiểm tra đồ thị import mỗi khi chạy Gradle test. Kiểm thử duyệt phiên kiểm tra cả loại thưởng, số điểm, số câu, người nhận và học kỳ.
- Các khai báo ánh xạ HTTP và tin nhắn, 15 lịch tác vụ và 268 khai báo giao dịch giữ nguyên khi so sánh theo nội dung và số lần xuất hiện. Chú thích tài liệu phân biệt `Game5Counts` và `Game5Detail` với các mô hình trùng tên. Các tên trường JSON giữ nguyên.

### Kết quả kiểm thử ngày 18/12/2026

Gradle chạy với JDK 25, PostgreSQL 18 có pgvector và Redis 7 tạm. Cả hai lần chạy đều dùng bộ kiểm thử PostgreSQL có điều kiện. Bản gốc biên dịch trong thư mục riêng để loại ảnh hưởng của các tệp lớp cũ.

| Bản kiểm tra | Tổng số ca | Đạt | Lỗi | Bỏ qua |
| --- | ---: | ---: | ---: | ---: |
| Bản gốc biên dịch sạch | 360 | 359 | 1 | 0 |
| Sau tái cấu trúc và bổ sung chú thích OpenAPI | 362 | 362 | 0 | 0 |

Lỗi ban đầu là kiểm tra mô tả API. Sau khi bổ sung chú thích, kiểm tra 191 thao tác và 257 mô hình không còn báo thiếu sót. Đối chiếu theo tên lớp và tên ca xác nhận vẫn có toàn bộ ca cũ, kể cả sau khi chuyển gói và đổi tên lớp kiểm thử duyệt tự động. Xem [báo cáo Gradle tại máy phát triển](../backend/build/reports/tests/test/index.html). Kết quả chỉ bao phủ các ca đã chạy. Dịch vụ ngoài như Firebase, R2, AI và Elasticsearch không được kiểm thử trực tiếp trên hạ tầng thật.

## Phạm vi và cách đọc kết quả

Đã quét 641 tệp Java thuộc 146 gói trong [mã nguồn chính của backend](../backend/src/main/java/com/frozenheart/backend). Với mỗi khai báo `import` nội bộ, kể cả `import static`, ghi một cạnh từ gói khai báo sang gói chứa kiểu được nhập. Bỏ cạnh tới chính gói đó và gộp các cạnh lặp. Đã đối chiếu các ví dụ dưới đây với nơi sử dụng trong mã.

Ở cấp gói Java có 20 cặp nhập trực tiếp theo cả hai chiều. Trong đó 17 cặp nằm hoàn toàn trong `core.entity`. Ba cặp còn lại liên quan đến trò chơi hóa, JWT và lưu trữ tệp. Khi gộp theo 18 thư mục con của `modules` và bỏ qua `core`, có 22 cặp mô-đun nhập lẫn nhau. Hai phép đếm dùng hai mức chi tiết khác nhau nên không cộng lại.

Các con số phản ánh khai báo trong mã nguồn, có thể bao gồm import thừa và bỏ sót kiểu viết bằng tên đầy đủ ngay trong thân lớp. Chúng không chứng minh có vòng khởi tạo bean Spring hay lỗi khi chạy. Chẳng hạn, [User.posts](../backend/src/main/java/com/frozenheart/backend/core/entity/user/User.java) và [Post.poster](../backend/src/main/java/com/frozenheart/backend/core/entity/post/Post.java) là hai phía của một quan hệ JPA. Chỉ cân nhắc bỏ chiều điều hướng khi đã kiểm tra truy vấn, ánh xạ và nơi sử dụng.

## Ưu tiên 1 — Phân định trách nhiệm chốt phiên

[QuestionReviewServiceImpl](../backend/src/main/java/com/frozenheart/backend/modules/session/service/impl/QuestionReviewServiceImpl.java) chốt phiên do giảng viên duyệt, gọi xử lý dự đoán và chuẩn bị bài đăng. [AiAutomatedReviewScheduler](../backend/src/main/java/com/frozenheart/backend/modules/session/service/impl/AutomatedSessionReview.java) cũng quyết định trạng thái câu hỏi, chốt phiên, gọi trực tiếp `QuestionDuplicateComparison.exactIdentity` và [`QuestionReviewServiceImpl.createPostAndAddFeed`](../backend/src/main/java/com/frozenheart/backend/modules/session/service/impl/AutomatedSessionReview.java). Khi quy tắc chốt phiên thay đổi, người sửa phải kiểm tra cả hai luồng.

Chiều ngược lại, [DuplicateDetectionServiceImpl](../backend/src/main/java/com/frozenheart/backend/modules/session/service/impl/DuplicateDetectionServiceImpl.java) gọi dịch vụ tạo vector của `ai`. Chỉ chuyển tác vụ định kỳ vẫn còn phụ thuộc ngược vì [AiIntegrationServiceImpl](../backend/src/main/java/com/frozenheart/backend/modules/session/service/impl/AiIntegrationServiceImpl.java) lưu câu hỏi và phát yêu cầu đối sánh lại.

**Đề xuất.** Đặt nghiệp vụ duyệt tự động và áp dụng bản chỉnh sửa câu hỏi trong `session`. Tác vụ định kỳ chỉ gọi điểm vào công khai của nghiệp vụ. Giữ phần gọi mô hình và tạo vector trong `ai`. Tách thao tác chốt dùng chung trong `session` để hai luồng cùng sử dụng. Giữ riêng quy tắc chọn câu, quyền của giảng viên, huy hiệu và nội dung thông báo từng luồng. Duy trì khóa, thao tác theo lô và giao dịch hiện có.

Với `session` và `gamification`, [luồng chốt phiên](../backend/src/main/java/com/frozenheart/backend/modules/session/service/impl/QuestionReviewServiceImpl.java) gọi tính kết quả dự đoán, còn [Game5ReviewService](../backend/src/main/java/com/frozenheart/backend/modules/session/service/Game5ReviewService.java) trực tiếp thu hồi câu hỏi. Nên để nghiệp vụ câu hỏi quyết định trạng thái và giao phần tính điểm cho trò chơi hóa. Ở bước tiếp theo, tách điều phối liên mô-đun khỏi hai dịch vụ, kiểm tra cả [khởi tạo dữ liệu trò chơi khi quản lý lớp](../backend/src/main/java/com/frozenheart/backend/modules/session/service/impl/CourseClassManagementServiceImpl.java) và các truy vấn đọc của trò chơi. Giữ chốt phiên và xử lý dự đoán trong cùng giao dịch.

## Ưu tiên 2 — Gỡ ba vòng phụ thuộc trực tiếp ở cấp gói

| Gói và bằng chứng | Thay đổi đề xuất |
| --- | --- |
| [Game6LlmQuestion.sourceType](../backend/src/main/java/com/frozenheart/backend/core/entity/prediction/Game6LlmQuestion.java) dùng `BankType` từ `modules.gamification.dto`. [GamePredictionResponse](../backend/src/main/java/com/frozenheart/backend/modules/gamification/dto/GamePredictionResponse.java) dùng `GameType` và `PredictionStatus` từ `core.entity.prediction`. | Đưa `BankType` và `LeaderboardPeriod` vào gói kiểu nghiệp vụ độc lập. Kiểm tra cả tiêu chí huy hiệu và khóa Redis. Giữ nguyên tên, thứ tự giá trị enum và dữ liệu trao đổi qua API. |
| [JwtPayload](../backend/src/main/java/com/frozenheart/backend/core/dto/jwt/JwtPayload.java) dùng ba enum thuộc `core.security`. [JwtService](../backend/src/main/java/com/frozenheart/backend/core/security/JwtService.java) tạo và đọc `JwtPayload`. | Đưa payload và các kiểu mô tả claim về cùng gói mô hình bảo mật. Tách việc lấy người dùng hiện tại từ ngữ cảnh Spring Security khỏi payload. |
| [LectureVideoUploadService](../backend/src/main/java/com/frozenheart/backend/modules/media/service/LectureVideoUploadService.java) lấy khóa Redis từ `MediaServiceImpl`. [R2StorageQuota](../backend/src/main/java/com/frozenheart/backend/modules/media/service/R2StorageQuota.java) dùng client trong `service.impl`. [MediaServiceImpl](../backend/src/main/java/com/frozenheart/backend/modules/media/service/impl/MediaServiceImpl.java) lại dùng `R2StorageQuota`. | Tách client R2 và các kiểu lưu trữ khỏi `service.impl`. Đặt khóa tệp chờ ở một nơi độc lập. Tách cả [khóa chủ sở hữu minh chứng](../backend/src/main/java/com/frozenheart/backend/modules/media/service/impl/MediaServiceImpl.java) để dịch vụ tệp không cần nhập [ReportEvidenceStorage](../backend/src/main/java/com/frozenheart/backend/modules/report/service/ReportEvidenceStorage.java). Giữ nguyên giá trị khóa, thời hạn và bước xác nhận tệp vĩnh viễn. |

## Kiểm chứng sau từng thay đổi

1. So sánh lại đồ thị ở cả hai mức. Kiểm tra mô-đun ngoài không nhập `session.service.impl`, thực thể không nhập DTO tính năng, dịch vụ không lấy hằng số từ lớp triển khai. Rà từng cặp mô-đun còn lại theo nghiệp vụ.
2. Chạy các bộ kiểm thử liên quan như `QuestionReviewServiceImplTest`, `AiAutomatedReviewSchedulerTest`, `DuplicateDetectionServiceImplTest` và `Game5ReviewTest`. Bổ sung ca kiểm tra nếu thiếu cho việc chốt đúng một lần, hoàn tác khi tính dự đoán thất bại và thu hồi theo nguồn giảng viên không thưởng giảng viên, không trừ điểm tác giả. Kiểm tra truy vấn theo lô để tránh N+1.
3. Khi thay đổi kiểu dùng chung hoặc lưu trữ, kiểm thử JWT, bảng xếp hạng, tải video, đính kèm minh chứng và dọn tệp chờ. So sánh định dạng API và dữ liệu đã lưu trước và sau thay đổi.
4. Khi tác giả chốt phạm vi và đã kiểm chứng mã, vẽ Hình 4.2 theo các phụ thuộc thực tế ở mức gói được lựa chọn. Ghi rõ phạm vi hình và các quan hệ còn tồn tại. Không dùng sơ đồ dự kiến để mô tả bản đang chạy.
