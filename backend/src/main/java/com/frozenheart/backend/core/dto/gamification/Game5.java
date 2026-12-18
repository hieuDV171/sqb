package com.frozenheart.backend.core.dto.gamification;

import io.swagger.v3.oas.annotations.media.Schema;
import com.frozenheart.backend.core.entity.session.QuestionOption;
import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport.Status;
import java.time.Instant;
import java.util.List;

public final class Game5 {
    private Game5() {}

    @Schema(name = "Game5Counts", description = "Số phiếu theo trạng thái xét duyệt")
    public record Counts(
            @Schema(description = "Số phiếu chờ xem xét", example = "3") long pending,
            @Schema(description = "Số phiếu được xác nhận", example = "2") long confirmed,
            @Schema(description = "Số phiếu bị bác bỏ", example = "1") long rejected) {}
    @Schema(description = "Trang kết quả truy vấn phiếu")
    public record Page<T>(
            @Schema(description = "Danh sách kết quả của trang hiện tại") List<T> items,
            @Schema(description = "Còn dữ liệu ở trang tiếp theo", example = "true") boolean hasMore) {}
    @Schema(description = "Thống kê phiếu theo câu hỏi")
    public record Group(
            @Schema(description = "ID câu hỏi được báo lỗi", example = "42") long questionId,
            @Schema(description = "Tên học phần", example = "Cơ sở dữ liệu") String subjectName,
            @Schema(description = "Mã lớp học phần", example = "IT4788-01") String classCode,
            @Schema(description = "Nội dung câu hỏi", example = "Khóa chính có đặc điểm nào?") String content,
            @Schema(description = "Số phiếu của câu hỏi theo bộ lọc", example = "2") long reportCount,
            @Schema(description = "Thời điểm cập nhật hoặc xử lý phiếu gần nhất", example = "2026-12-18T02:00:00Z") Instant lastActivity,
            @Schema(description = "Câu hỏi đã bị thu hồi do xác nhận sai sót", example = "true") boolean confirmedError) {}
    @Schema(description = "Thông tin một phiếu trong hàng đợi xét duyệt")
    public record Report(
            @Schema(description = "Mã định danh phiếu dùng khi xét duyệt", example = "abc123") String reportKey,
            @Schema(description = "Mô tả sai sót do người gửi cung cấp", example = "Đáp án B cũng đúng.") String description,
            @Schema(description = "Thời điểm gửi phiếu", example = "2026-12-15T02:00:00Z") Instant createdAt,
            @Schema(description = "Thời điểm cập nhật phiếu", example = "2026-12-16T02:00:00Z") Instant updatedAt,
            @Schema(description = "Trạng thái xét duyệt phiếu") Status status,
            @Schema(description = "Thời điểm ra quyết định", example = "2026-12-18T02:00:00Z") Instant reviewedAt,
            @Schema(description = "Ghi chú của người xét duyệt", example = "Đã đối chiếu đáp án.") String reviewNote,
            @Schema(description = "Phiếu xuất phát từ đề nghị xem xét xung đột đáp án", example = "false") boolean staffRequest) {}
    @Schema(name = "Game5Detail", description = "Câu hỏi và các phiếu cần xem xét")
    public record Detail(
            @Schema(description = "ID câu hỏi được báo lỗi", example = "42") long questionId,
            @Schema(description = "Tên học phần", example = "Cơ sở dữ liệu") String subjectName,
            @Schema(description = "Mã lớp học phần", example = "IT4788-01") String classCode,
            @Schema(description = "Nội dung câu hỏi", example = "Khóa chính có đặc điểm nào?") String content,
            @Schema(description = "Đường dẫn hình ảnh của câu hỏi", example = "[\"https://example.org/question.png\"]") List<String> imageUrls,
            @Schema(description = "Các phương án trả lời") List<QuestionOption> options,
            @Schema(description = "Lời giải của câu hỏi", example = "Khóa chính xác định duy nhất một bản ghi.") String explanation,
            @Schema(description = "Câu hỏi đã bị thu hồi do xác nhận sai sót", example = "true") boolean confirmedError,
            @Schema(description = "Các phiếu liên quan đến câu hỏi") List<Report> reports) {}
    // Do not expose a per-report verdict or points to the reporter.
    @Schema(description = "Báo lỗi của người dùng hiện tại")
    public record Submission(
            @Schema(description = "ID câu hỏi được báo lỗi", example = "42") long questionId,
            @Schema(description = "ID phiên đề xuất", example = "30") long sessionId,
            @Schema(description = "Tên học phần", example = "Cơ sở dữ liệu") String subjectName,
            @Schema(description = "Nội dung câu hỏi", example = "Khóa chính có đặc điểm nào?") String content,
            @Schema(description = "Mô tả sai sót do người gửi cung cấp", example = "Đáp án B cũng đúng.") String description,
            @Schema(description = "Thời điểm gửi hoặc cập nhật báo lỗi", example = "2026-12-15T02:00:00Z") Instant submittedAt,
            @Schema(description = "Phiếu đã được xử lý, không tiết lộ kết quả xét duyệt", example = "true") boolean reviewed) {}
}
