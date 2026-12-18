package com.frozenheart.backend.modules.notification.service;

import com.frozenheart.backend.core.dto.event.PushNotificationEvent;
import com.frozenheart.backend.core.entity.notification.Notification;
import com.frozenheart.backend.core.entity.user.PushNotificationType;
import com.frozenheart.backend.persistence.notification.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class NotificationWriter implements NotificationDelivery {

    private final NotificationRepository notificationRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final SimpMessagingTemplate messagingTemplate;

    @Override
    @Transactional
    public void create(Notification notification) {
        notificationRepository.save(notification);
        eventPublisher.publishEvent(new NotificationsCreated(List.of(notification.getReceiver().getId())));
    }

    @Override
    @Transactional
    public void createAll(List<Notification> notifications) {
        if (notifications.isEmpty()) return;

        notificationRepository.saveAll(notifications);
        publishCreated(notifications);
    }

    @Override
    @Transactional
    public void createWithPush(PushMessage message, PushNotificationType pushType) {
        Notification saved = notificationRepository.save(message.notification());
        publishCreated(List.of(saved));
        eventPublisher.publishEvent(new PushNotificationEvent(List.of(message.deliveryFor(saved)), pushType));
    }

    @Override
    @Transactional
    public void createAllWithPush(List<PushMessage> messages, PushNotificationType pushType) {
        if (messages.isEmpty()) return;

        List<Notification> saved = notificationRepository.saveAll(messages.stream().map(PushMessage::notification).toList());
        publishCreated(saved);
        List<PushNotificationEvent.Delivery> deliveries = IntStream.range(0, saved.size())
                .mapToObj(index -> messages.get(index).deliveryFor(saved.get(index)))
                .toList();
        eventPublisher.publishEvent(new PushNotificationEvent(deliveries, pushType));
    }

    private void publishCreated(List<Notification> notifications) {
        List<Long> receiverIds = notifications.stream()
                .map(notification -> notification.getReceiver().getId())
                .distinct()
                .toList();
        eventPublisher.publishEvent(new NotificationsCreated(receiverIds));
    }

    public void changed(List<Long> receivers) {
        if (!receivers.isEmpty()) eventPublisher.publishEvent(new NotificationsCreated(receivers));
    }

    public void notifyRecipients(NotificationsCreated event) {
        for (Long receiverId : event.receiverIds()) {
            messagingTemplate.convertAndSendToUser(receiverId.toString(), "/queue/notifications",
                    Map.of("event_type", "NOTIFICATIONS_CHANGED"));
        }
    }

    public record NotificationsCreated(List<Long> receiverIds) {}
}
