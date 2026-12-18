package com.frozenheart.backend.modules.gamification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Kết quả tìm người dùng trong bảng xếp hạng")
public record LeaderboardSearchResponse(
        @Schema(description = "Các thành viên khớp điều kiện tìm kiếm") List<LeaderboardEntryDto> entries,
        @Schema(description = "Mốc tiếp tục tìm kiếm ở trang kế tiếp", example = "eyJpZCI6NDJ9") String after) {}
