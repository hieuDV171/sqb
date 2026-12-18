package com.frozenheart.backend.modules.notification.scheduler;

import com.frozenheart.backend.modules.notification.service.SocialPushTrial;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "sqb.social.push-enabled", havingValue = "true", matchIfMissing = true)
public class SocialPushScheduler {
    private final SocialPushTrial trial;

    @Scheduled(fixedDelay = 15000)
    public void dispatch() {
        trial.dispatch();
    }
}
