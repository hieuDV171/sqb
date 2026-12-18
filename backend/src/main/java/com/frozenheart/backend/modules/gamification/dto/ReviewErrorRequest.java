package com.frozenheart.backend.modules.gamification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Quyết định của giảng viên hoặc quản trị viên đối với một phiếu")
public record ReviewErrorRequest(
        @Schema(description = "Mã định danh phiếu dùng khi xét duyệt", example = "abc123") @NotBlank @Size(max = 100) String reportKey,
        @Schema(description = "Xác nhận câu hỏi có sai sót", example = "true") @NotNull Boolean confirmed,
        @Schema(description = "Ghi chú khi xử lý phiếu", example = "Đã kiểm tra đáp án.") @Size(max = 500) String notes
) {}
