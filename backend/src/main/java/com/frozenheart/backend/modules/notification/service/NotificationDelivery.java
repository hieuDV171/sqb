package com.frozenheart.backend.modules.notification.service;

import com.frozenheart.backend.core.dto.event.PushNotificationEvent;
import com.frozenheart.backend.core.entity.notification.Notification;
import com.frozenheart.backend.core.entity.notification.NotificationType;
import com.frozenheart.backend.core.entity.user.PushNotificationType;
import java.util.List;

public interface NotificationDelivery {
    void create(Notification notification);

    void createAll(List<Notification> notifications);

    void createWithPush(PushMessage message, PushNotificationType pushType);

    void createAllWithPush(List<PushMessage> messages, PushNotificationType pushType);

    record PushMessage(Notification notification, String title, String body, String targetUrl) {
        public PushMessage(Notification notification) {
            this(notification, notification.getTitle(), notification.getBody(), notification.getTargetUrl());
        }

        PushNotificationEvent.Delivery deliveryFor(Notification saved) {
            String destination = saved.getType() == NotificationType.GAME5_SEMESTER_RECAP
                    ? "/notifications?detail=" + saved.getId() : targetUrl;
            return new PushNotificationEvent.Delivery(saved.getId(), saved.getReceiver().getId(), title, body,
                    saved.getIconUrl(), saved.getTargetType(), saved.getTargetId(), destination, saved.getType());
        }
    }
}
