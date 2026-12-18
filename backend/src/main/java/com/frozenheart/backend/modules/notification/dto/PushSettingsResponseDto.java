package com.frozenheart.backend.modules.notification.dto;

import com.frozenheart.backend.core.entity.user.PushNotificationType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Thông tin cấu hình thông báo đẩy của người dùng")
public class PushSettingsResponseDto {

    @Schema(description = "Trạng thái bật/tắt toàn bộ thông báo đẩy", example = "true")
    private boolean pushEnabled;
    @Schema(description = "Trạng thái thử nghiệm thông báo đẩy cho hoạt động xã hội", example = "true")
    private boolean socialTrial;
    @Schema(description = "Nhận thông báo đẩy về phản hồi bình luận", example = "false")
    private boolean replies;
    @Schema(description = "Nhận thông báo đẩy khi có lời mời kết bạn", example = "true")
    private boolean invitations;
    @Schema(description = "Nhận thông báo đẩy về bình luận", example = "true")
    private boolean comments;
    @Schema(description = "Nhận thông báo đẩy khi lời mời kết bạn được chấp nhận", example = "true")
    private boolean acceptances;

    @Schema(description = "Cấu hình chi tiết theo từng danh mục thông báo (SOCIAL, ACADEMIC, GAMIFICATION, SYSTEM)")
    private Map<PushNotificationType, PushCategorySettingDto> categories;

    @Schema(description = "Cấu hình khung giờ yên tĩnh không làm phiền")
    private QuietHoursDto quietHours;

    @Schema(description = "Bật/tắt âm thanh thông báo", example = "true")
    private boolean soundEnabled;

    @Schema(description = "Bật/tắt rung thông báo", example = "true")
    private boolean vibrationEnabled;
}
