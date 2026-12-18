# Kế hoạch viết Chương 4 của ĐATN SQB

**Phân tích thiết kế, triển khai và đánh giá hệ thống**

Theo hướng dẫn trong `Chuong/4_Ket_qua_thuc_nghiem.tex` của mẫu SOICT dành cho đồ án ứng dụng. Tệp gốc vẫn chứa hướng dẫn. Kế hoạch này dùng để soạn từng mục và kiểm tra tiến độ.

## 1. Câu hỏi xuyên suốt chương

Khi giảng viên phụ trách nhiều lớp chốt một phiên đề xuất, SQB làm thế nào để sinh viên nhận đúng kết quả, dự đoán được chấm một lần và câu hỏi đủ điều kiện có thể được dùng cho luyện tập, tạo đề?

Dùng UC05 làm ví dụ xuyên suốt. Bắt đầu từ sinh viên trao đổi trên bảng tin (UC01), nộp phiên theo lớp (UC02) và có thể dự đoán (UC03). Giảng viên duyệt từng câu (UC04) rồi chốt phiên (UC05). Theo dõi tiếp cách một báo lỗi được thẩm định (UC06) ảnh hưởng đến nguồn câu cho đề mới (UC07). Đây là các hoạt động liên quan, không phải bảy bước bắt buộc của một quy trình. Chẳng hạn, sinh viên có thể nộp phiên mà chưa đăng bài hoặc không gửi dự đoán.

**Tình huống minh họa đề xuất.** Chuẩn bị hai lớp cùng học phần với hai giảng viên khác nhau, một sinh viên nộp phiên ba câu và một sinh viên khác luyện tập. Chấp nhận hai câu, để câu thứ ba chờ đến lúc chốt. Theo dõi kết quả duyệt, dự đoán theo nguồn biên soạn, thông báo và bài đăng. Sau đó xác nhận lỗi ở một câu đã duyệt, kiểm tra nguồn tạo đề mới. Dùng dữ liệu thử riêng cho bài toán sáu câu của Bảng 3.1. Đây là kế hoạch dựng dữ liệu, chưa phải kết quả thử nghiệm.

## 2. Bố cục và dung lượng

Mẫu nêu giới hạn cho một số mục con. Phương án dưới đây dự trù **24 trang** kể cả hình và bảng. Có thể điều chỉnh các phần không quy định độ dài sau khi dàn trang.

| Phần | Số trang dự kiến | Yêu cầu và kết quả cần có |
|---|---:|---|
| Mở đầu và kết chương | 0,5 | Hai đoạn văn thường. Mở đầu nối với kết Chương 3 và giới thiệu 4.1–4.5. Kết chương chốt những kết quả đã kiểm chứng và dẫn sang Chương 5. |
| 4.1.1 Lựa chọn kiến trúc phần mềm | 1,5 | Mẫu yêu cầu 1–3 trang. Giải thích lựa chọn backend nguyên khối chia mô-đun, web React và dịch vụ AI phụ trợ. Nêu ranh giới xử lý, dữ liệu dùng chung, lý do gom giao dịch chốt phiên và lý do tách xử lý mô hình. |
| 4.1.2 Thiết kế tổng quan | 1,5 | Biểu đồ gói UML theo tầng, hướng phụ thuộc và nhiệm vụ của mỗi nhóm gói. Phân biệt sự phụ thuộc trong mã với đường truyền dữ liệu khi chạy. |
| 4.1.3 Thiết kế chi tiết gói | 3 | Nhóm các gói theo nghiệp vụ. Trong mỗi gói chỉ ghi tên lớp. Vẽ đúng quan hệ có trong mã và giải thích cách cộng tác sau từng hình. |
| 4.2.1 Thiết kế giao diện | 2,5 | Mẫu yêu cầu 2–3 trang. Nêu kích thước và độ phân giải màn hình, khả năng hiển thị màu của môi trường mục tiêu, bố cục, điều khiển, phản hồi, màu và trạng thái. Minh họa bằng bản phác thảo. |
| 4.2.2 Thiết kế lớp | 3,5 | Mẫu yêu cầu 3–4 trang, 2–4 lớp và biểu đồ trình tự hoặc giao tiếp cho 2–3 use case. Chọn 4 lớp và 2 biểu đồ trình tự. |
| 4.2.3 Thiết kế cơ sở dữ liệu | 3 | Mẫu yêu cầu 2–4 trang. Biểu đồ E–R, bội số, chuyển sang bảng PostgreSQL, khóa và ràng buộc. Nêu trường hợp phải bảo đảm bằng giao dịch ở tầng nghiệp vụ. |
| 4.3.1 Thư viện và công cụ sử dụng | 1 | Bảng mục đích, tên, phiên bản thực dùng và URL. Xoay ngang nếu cần. |
| 4.3.2 Kết quả đạt được | 1 | Sản phẩm đã đóng gói, vai trò, số dòng mã, số lớp, số gói, dung lượng mã nguồn và dung lượng từng sản phẩm. Nêu cách đo và mốc mã nguồn. |
| 4.3.3 Minh họa các chức năng chính | 2,5 | Ảnh sản phẩm đang chạy với dữ liệu thử, mỗi ảnh có lời giải thích ngắn về thao tác và kết quả. |
| 4.4 Kiểm thử | 2,5 | Mẫu yêu cầu 2–3 trang, 2–3 chức năng trọng tâm. Nêu kỹ thuật, ca kiểm thử, kết quả thực tế, thống kê và nguyên nhân nếu có ca không đạt. |
| 4.5 Triển khai | 1,5 | Mô hình, máy chủ hoặc thiết bị, cấu hình, cách triển khai và kết quả đo nếu có. Phân biệt cấu hình dự kiến với môi trường đã chạy. |

## 3. Hình và bằng chứng cần chuẩn bị

Số hình dưới đây là dự kiến. Khi soạn dùng nhãn LaTeX và tham chiếu tự động. Nếu hình chưa có, để chỗ biên dịch được bằng `\IfFileExists`, kèm câu dẫn, chú thích, nhãn, tên tệp và ghi chú quan hệ cần vẽ. Khi tác giả yêu cầu vẽ, lưu cả bản draw.io và PDF. Ảnh sản phẩm dùng ảnh chụp thật, loại dữ liệu cá nhân.

| Hình | Mục và tệp dự kiến trong Hinhve | Cần thể hiện |
|---|---|---|
| 4.1 | 4.1.1 · `kien-truc-sqb.pdf` | Trình duyệt, backend Spring Boot, dịch vụ FastAPI và các hệ lưu trữ, tìm kiếm thực dùng. Ghi HTTP, WebSocket/STOMP và chiều gọi. |
| 4.2 | 4.1.2 · `goi-tong-quan-sqb.pdf` | Các gói UML theo tầng. Đối chiếu phụ thuộc giữa controller, service, repository, thực thể và các gói dùng chung. |
| 4.3 | 4.1.3 · `goi-trao-doi.pdf` | Đăng bài, phân phối lên bảng tin và thông báo. Phân biệt bài do sinh viên đăng với bài kết quả duyệt. |
| 4.4 | 4.1.3 · `goi-nop-duyet.pdf` | Lớp học phần, nộp phiên, duyệt từng câu, chốt phiên và gọi xử lý dự đoán. |
| 4.5 | 4.1.3 · `goi-tham-dinh-tao-de.pdf` | Thẩm định, trạng thái câu và truy vấn nguồn tạo đề. Không vẽ dịch vụ thẩm định gọi trực tiếp dịch vụ tạo đề nếu hai bên chỉ chia sẻ dữ liệu. |
| 4.6 | 4.2.1 · `phac-thao-nop-phien.pdf` | Bố cục sinh viên chọn lớp, soạn nhiều câu, nhận lỗi theo từng câu và gửi dự đoán tùy chọn. |
| 4.7 | 4.2.1 · `phac-thao-xet-duyet.pdf` | Bố cục giảng viên lọc theo lớp, xem cảnh báo, duyệt từng câu và chốt phiên. |
| 4.8 | 4.2.2 · `lop-xet-duyet.pdf` | Bốn lớp chủ đạo, thuộc tính, phương thức và quan hệ thực tế. |
| 4.9 | 4.2.2 · `trinh-tu-nop-phien.pdf` | UC02, từ xác thực lớp đến xác nhận lưu phiên. Chỉ ra điểm chuyển sang UC03 riêng sau khi có mã phiên. |
| 4.10 | 4.2.2 · `trinh-tu-chot-phien.pdf` | UC05, phân quyền, khóa, xử lý câu chờ, chốt và ghi nhận kết quả. Nhánh đã chốt phải dừng trước tính điểm. |
| 4.11 | 4.2.3 · `er-lop-va-cau-hoi.pdf` | Người dùng, học phần, kỳ học, lớp, đăng ký lớp, phiên, câu hỏi, chủ đề. |
| 4.12 | 4.2.3 · `er-khai-thac-cau-hoi.pdf` | Phiên và câu hỏi nối sang dự đoán, lịch sử điểm, báo lỗi, đề và câu trong đề. Phân biệt liên kết nghiệp vụ với khóa ngoại vật lý. |
| 4.13–4.15 | 4.3.3 · `ket-qua-nop-phien.png`, `ket-qua-xet-duyet.png`, `ket-qua-tao-de.png` | Ba cụm ảnh thật. Nộp và dự đoán, duyệt và kết quả trên bảng tin, thẩm định và cơ cấu đề. Có thể ghép hai trạng thái trong một hình nếu chữ còn đọc được. |
| 4.16 | 4.5 · `trien-khai-sqb.pdf` | Vị trí chạy từng thành phần, kết nối và tài nguyên triển khai đã kiểm chứng. Không đưa mật khẩu, khóa hoặc thông tin riêng của máy chủ vào hình. |

## 4. Căn cứ để viết và kiểm tra

- **Kiến trúc.** Đọc `ARCHITECTURE.md`, đối chiếu `webclient/src/features`, `backend/src/main/java/com/frozenheart/backend/modules`, `core/entity` và `aisidecar/embedding_service.py`. Kiểm tra import, interface, lớp triển khai, quan hệ ánh xạ và nơi gọi trước khi vẽ. Nếu phát hiện phụ thuộc vòng hoặc bỏ qua tầng, nêu đúng phạm vi và hạn chế. Không ép mọi loại quan hệ UML vào cùng một hình.
- **Giao diện.** Đối chiếu `design-system/sqb-network/MASTER.md` với giao diện web hiện có. Nếu phác thảo được dựng lại từ sản phẩm, ghi rõ là bản mô tả bố cục. Ghi kích thước vùng hiển thị thực đã thử, phân biệt với thông số màn hình vật lý.
- **Bốn lớp trong 4.2.2.** `Session` giữ lớp, người nộp và trạng thái phiên. `Question` giữ kết quả từng câu và xử lý thu hồi. `QuestionReviewServiceImpl` điều phối `completeSessionReview`. `GamificationServiceImpl` nhận kết quả qua `onSessionsFinalized`. Kiểm tra quan hệ qua interface `GamificationService`. Mô tả những trường, chữ ký phương thức và điều kiện quan trọng cho hai luồng. Lớp phụ trợ có thể xuất hiện trong biểu đồ trình tự.
- **Dữ liệu.** Đối chiếu entity, Liquibase và lược đồ đang chạy. Xác nhận cách lưu phương án, nguồn biên soạn và liên kết dự đoán trước khi mô hình hóa. Giữ khóa ghép người gửi và câu hỏi của `question_error_reports`. Phân biệt `report_source` với `status` theo ADR-115. Kiểm tra việc loại câu khỏi nguồn tạo đề mới và ảnh hưởng tới đề đã lưu một cách riêng biệt.
- **Công cụ và số đo.** Kiểm tra `backend/build.gradle`, Gradle wrapper, `webclient/package-lock.json`, `aisidecar/requirements.txt` và phiên bản thực cài. Đo trên một mốc mã nguồn, thống nhất phạm vi đếm, tách mã kiểm thử và loại thư viện tải về, mã sinh tự động, thư mục build. Ghi rõ đơn vị và loại sản phẩm khi đo dung lượng. Không suy số liệu từ tài liệu tổng quan cũ.
- **Triển khai.** Đối chiếu `docker-compose.prod.yml`, tệp Dockerfile, cấu hình web và tình trạng chạy thực tế. Ghi CPU, RAM, hệ điều hành, phiên bản, nơi lưu ảnh và cách kiểm tra dịch vụ. Chỉ công bố số người dùng, độ trễ, tải hoặc phản hồi nếu có phép đo và điều kiện đo. Nếu chỉ xác minh được môi trường thử nghiệm, mô tả đúng môi trường đó.

## 5. Kế hoạch kiểm thử cho mục 4.4

| Chức năng | Kỹ thuật và tình huống | Điều cần kiểm chứng |
|---|---|---|
| UC05 Chốt phiên | Chuyển trạng thái, phân lớp quyền, gửi lặp và thử hai yêu cầu đồng thời | Phiên còn câu chờ, phiên đã duyệt hết, không có câu được chấp nhận, giảng viên khác lớp. Đối chiếu trạng thái, điểm trò chơi, bài đăng và thông báo. Tách ca gửi lặp tuần tự khỏi ca đồng thời với CSDL thật trong môi trường thử. |
| UC06 Thẩm định | Bảng quyết định theo nguồn phiếu, kết luận và lịch sử xử lý | Với báo lỗi trò chơi, nhiều người báo đúng được ghi nhận riêng và tác giả chỉ bị trừ một lần. Với đề nghị do mâu thuẫn đáp án, không thưởng giảng viên và không phạt tác giả. Kiểm tra cả trường hợp từ chối và gửi lại. |
| UC07 Tạo đề | Phân lớp tương đương và giá trị biên | Kiểm tra tổng tỷ lệ 99%, 100%, 101%, đủ hoặc thiếu một câu, hai tiêu chí riêng đều đủ nhưng kết hợp chỉ chọn được 5/6 như Bảng 3.1. Sau khi bổ sung một câu khó thuộc A, thử lại. Kiểm tra không lưu đề thiếu câu. |

Xuất phát từ `QuestionReviewServiceImplTest`, `Game1ResolutionTest`, `Game5ReviewTest`, `Game5ReviewLedgerTest`, `Game5QueueTest` và `ExamServiceImplTest`. Rà từng ca đã có, bổ sung ca thiếu rồi chạy lại. Chưa coi các ca đề xuất ở trên là đã đạt. Bảng kết quả cần có mã ca, điều kiện, dữ liệu, kết quả mong đợi, thực tế và kết luận. Phân biệt số kịch bản nghiệp vụ với số phương thức kiểm thử tự động. Đưa bảng dài vào phụ lục.

## 6. Thứ tự hoàn thiện

Lịch đề xuất để còn thời gian gửi giảng viên hướng dẫn trước hạn nộp quyển 12/01/2027. Các mốc là mục tiêu làm việc, có thể dịch chuyển theo phản hồi và thời gian kiểm thử.

| Thời gian | Mốc hoàn thành |
|---|---|
| 18–19/12/2026 | Rà UC04, UC06, viết mở đầu và 4.1. Kiểm tra sớm khả năng chạy ứng dụng và chuẩn bị tài khoản thử. |
| 20–22/12 | Hoàn thiện 4.2 và đối chiếu các biểu đồ với mã nguồn. |
| 23–24/12 | Hoàn thiện 4.3, chụp giao diện và ghi số liệu. Chạy thử các ca cần CSDL để phát hiện sớm trở ngại. |
| 25–26/12 | Chốt kết quả 4.4, môi trường 4.5 và kết chương. |
| 27/12 | Kiểm tra toàn chương, chuẩn bị bản gửi giảng viên. Dành thời gian sau đó cho Chương 5–6, phản hồi, phụ lục và hoàn thiện quyển. |

### Danh sách kiểm tra khi viết

1. Đối chiếu UC04, UC06 và mục 2.4 với ADR-114, ADR-115. Phân biệt quyết định về câu đang duyệt với thu hồi hoặc đề nghị thẩm định câu trong ngân hàng. Chưa tự sửa các chương cũ trong bước lập kế hoạch.
2. Viết đoạn mở đầu Chương 4, sau đó hoàn thiện 4.1.1, Hình 4.1 và lời giải thích. Tiếp tục lần lượt 4.1.2 và 4.1.3.
3. Hoàn thiện 4.2 theo thứ tự giao diện, lớp, dữ liệu. Kiểm tra tính nhất quán của tên lớp, bội số, trạng thái và số thứ tự use case giữa các hình.
4. Chốt mốc mã nguồn, ghi phiên bản, dựng dữ liệu thử, đo sản phẩm và chụp màn hình để viết 4.3. Thay tham chiếu mẫu sai `table:my_label` bằng nhãn trùng với bảng công cụ.
5. Chạy các ca của 4.4, xác minh môi trường ở 4.5 và viết kết chương. Sau mỗi mục, biên dịch từ `DoAn.tex`, rà số trang, chữ trong hình, tham chiếu và cảnh báo. Chỉ đóng mục khi số liệu và minh họa đã được đối chiếu.
6. Chương 5 phân tích quyết định thiết kế, giới hạn và bằng chứng riêng của các giải pháp dự đoán, Thợ săn lỗi, đối sánh và phân bổ đề. Nếu bổ sung đánh giá ngưỡng pHash vào Chương 5, rà lại mô tả bố cục tại mục 1.4. Chưa coi ngưỡng 5 là tối ưu hoặc khẳng định trò chơi làm tăng hứng thú khi chưa đánh giá.
