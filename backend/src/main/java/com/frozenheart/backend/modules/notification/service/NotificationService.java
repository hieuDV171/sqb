package com.frozenheart.backend.modules.notification.service;

import com.frozenheart.backend.modules.notification.dto.*;

public interface NotificationService {

    NotificationListResponseDto getMyNotifications(Long after, Integer limit);

    NotificationDto getDetail(Long notificationId);

    ReadNotificationResponseDto markNotificationAsRead(Long notificationId);

    void markAllNotificationsAsRead();

    PushSettingsResponseDto getPushSettings();

    PushSettingsResponseDto updatePushSettings(UpdatePushSettingsRequestDto request);
}
