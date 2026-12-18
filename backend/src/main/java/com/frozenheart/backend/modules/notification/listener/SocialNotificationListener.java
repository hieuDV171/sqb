package com.frozenheart.backend.modules.notification.listener;

import com.frozenheart.backend.modules.notification.service.SocialNotifications;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SocialNotificationListener {
    private final SocialNotifications notifications;

    @EventListener
    public void refresh(SocialNotifications.VisibilityChanged event) {
        notifications.refresh(event);
    }

    @EventListener
    public void comment(SocialNotifications.CommentCreated event) {
        notifications.comment(event);
    }
}
