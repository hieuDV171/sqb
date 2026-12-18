package com.frozenheart.backend.modules.conversation.scheduler;

import com.frozenheart.backend.modules.conversation.service.ChatPresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChatPresenceScheduler {
    private final ChatPresenceService presence;

    @Scheduled(fixedDelay = 1_000)
    public void publishChanges() {
        presence.publishChanges();
    }
}
