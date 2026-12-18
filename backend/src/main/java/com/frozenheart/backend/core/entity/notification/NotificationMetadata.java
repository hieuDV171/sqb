package com.frozenheart.backend.core.entity.notification;

import lombok.*;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Metadata thông báo; các trường được dùng tùy notification type")
public class NotificationMetadata {

    // Stable, single-word JSON keys also used by the PostgreSQL inbox queries.
    @Schema(description = "Khóa nhóm các thông báo liên quan", example = "requests")
    private String bucket;
    @Schema(description = "Sự kiện còn chờ xử lý gửi thông báo đẩy", example = "true")
    private Boolean pending;
    @Schema(description = "Sự kiện đã được thu hồi", example = "false")
    private Boolean withdrawn;
    @Schema(description = "Thời điểm gửi thông báo đẩy tính bằng giây Unix", example = "1797559200")
    private Long pushed;
    @Schema(description = "ID bình luận phát sinh thông báo", example = "45")
    private Long source;
    @Schema(description = "ID bình luận cha", example = "37")
    private Long parentCommentId;
    @Schema(description = "Số người thực hiện trong nhóm thông báo", example = "2")
    private Integer actorCount;
    @Schema(description = "Số sự kiện trong nhóm thông báo", example = "4")
    private Integer eventCount;

    @Schema(description = "Các câu hỏi được xác nhận kèm thông tin cộng điểm trong thông báo tương ứng")
    private List<ConfirmedQuestionDto> confirmedQuestions;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Một câu hỏi được duyệt và phần thưởng được thông báo")
    public static class ConfirmedQuestionDto {
        @Schema(description = "ID câu hỏi được duyệt", example = "42")
        private Long questionId;
        @Schema(description = "Tên môn học của câu hỏi", example = "Cơ sở dữ liệu")
        private String subjectName;
        @Schema(description = "Trích đoạn nội dung câu hỏi", example = "Khóa chính của một bảng có tính chất nào?")
        private String questionSnippet;
        @Schema(description = "Số điểm thưởng cho câu hỏi này", example = "2.5")
        private double points;
    }
}
