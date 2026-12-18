package com.frozenheart.backend.modules.media.scheduler;

import com.frozenheart.backend.modules.media.service.R2StorageQuota;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StorageQuotaScheduler {
    private final R2StorageQuota quota;

    @Scheduled(fixedDelayString = "PT5M")
    public void reconcile() {
        quota.reconcile();
    }
}
