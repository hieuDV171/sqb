package com.frozenheart.backend.modules.report.listener;

import com.frozenheart.backend.modules.report.service.ModerationPostSync;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class ModerationPostListener {
    private final ModerationPostSync posts;

    @Async
    @TransactionalEventListener
    public void afterCommit(ModerationPostSync.Requested request) {
        posts.afterCommit(request);
    }
}
