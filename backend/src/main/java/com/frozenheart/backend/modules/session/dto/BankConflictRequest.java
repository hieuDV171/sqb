package com.frozenheart.backend.modules.session.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Yêu cầu xử lý câu trong ngân hàng có đáp án mâu thuẫn")
public record BankConflictRequest(
        @Schema(description = "Thu hồi câu hỏi hoặc đề nghị người có quyền xem xét") @NotNull Action action,
        @Schema(description = "Lý do cần xem xét lại câu hỏi", example = "Đáp án đúng chưa tính trường hợp khóa ghép.") @NotBlank @Size(max = 500) String reason) {
    public enum Action { WITHDRAW, REQUEST_REVIEW }
}
