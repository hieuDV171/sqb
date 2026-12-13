package com.frozenheart.backend.modules.notification.service;

import com.frozenheart.backend.core.dto.event.PushNotificationEvent;
import com.frozenheart.backend.core.entity.user.PushNotificationType;
import com.frozenheart.backend.modules.notification.repository.NotificationInbox;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "sqb.social.push-enabled", havingValue = "true", matchIfMissing = true)
public class SocialPushTrial {
    private final NotificationInbox inbox;
    private final ApplicationEventPublisher events;

    @Scheduled(fixedDelay = 15000)
    @Transactional
    public void dispatch() {
        var deliveries = inbox.claimPushes();
        if (!deliveries.isEmpty()) {
            events.publishEvent(new PushNotificationEvent(deliveries, PushNotificationType.SOCIAL));
        }
    }
}
