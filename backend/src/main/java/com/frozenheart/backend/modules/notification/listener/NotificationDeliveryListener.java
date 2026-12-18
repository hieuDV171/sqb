package com.frozenheart.backend.modules.notification.listener;

import com.frozenheart.backend.modules.notification.service.NotificationWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class NotificationDeliveryListener {
    private final NotificationWriter writer;

    @TransactionalEventListener
    public void notifyRecipients(NotificationWriter.NotificationsCreated event) {
        writer.notifyRecipients(event);
    }
}
