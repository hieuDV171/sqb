package com.frozenheart.backend.modules.conversation.listener;

import com.frozenheart.backend.modules.conversation.service.ChatPresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Component
@RequiredArgsConstructor
public class ChatPresenceListener {
    private final ChatPresenceService presence;

    @EventListener
    public void disconnected(SessionDisconnectEvent event) {
        presence.disconnected(event);
    }
}
