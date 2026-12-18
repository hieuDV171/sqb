package com.frozenheart.backend.modules.session.listener;

import com.frozenheart.backend.modules.session.service.DuplicateCheckRequested;
import com.frozenheart.backend.modules.session.service.DuplicateDetectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class DuplicateCheckListener {
    private final DuplicateDetectionService checks;

    @TransactionalEventListener
    public void checkAfterCommit(DuplicateCheckRequested event) {
        checks.asyncCheckDuplicates(event.sessionId());
    }
}
