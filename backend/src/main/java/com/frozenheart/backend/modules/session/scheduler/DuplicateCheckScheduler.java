package com.frozenheart.backend.modules.session.scheduler;

import com.frozenheart.backend.modules.session.service.DuplicateDetectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DuplicateCheckScheduler {
    private final DuplicateDetectionService checks;

    @Scheduled(fixedDelayString = "${sqb.duplicate-check.poll-ms:60000}")
    public void drainDueChecks() {
        checks.drainDueChecks();
    }
}
