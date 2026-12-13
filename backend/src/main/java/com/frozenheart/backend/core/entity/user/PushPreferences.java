package com.frozenheart.backend.core.entity.user;

import lombok.*;

import java.time.LocalTime;
import java.util.EnumMap;
import java.util.Map;

@Getter
@Setter
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PushPreferences {
    private boolean pushEnabled;
    @Builder.Default
    private boolean replies = true;
    @Builder.Default
    private boolean invitations = true;
    private boolean comments;
    @Builder.Default
    private boolean acceptances = true;

    private Map<PushNotificationType, CategorySetting> categories;

    private QuietHour quietHour;

    private boolean soundEnabled;

    private boolean vibrationEnabled;

    public static PushPreferences createDefault() {
        Map<PushNotificationType, CategorySetting> categories = new EnumMap<>(PushNotificationType.class);
        for (PushNotificationType type : PushNotificationType.values()) {
            categories.put(type, CategorySetting.builder()
                    .enabled(true)
                    .description(type.getDescription())
                    .build());
        }

        QuietHour quietHour = QuietHour.builder()
                .enabled(false)
                .startTime(LocalTime.of(22, 0))
                .endTime(LocalTime.of(7, 0))
                .build();

        return PushPreferences.builder()
                .pushEnabled(true)
                .categories(categories)
                .quietHour(quietHour)
                .soundEnabled(true)
                .vibrationEnabled(true)
                .build();
    }
}
