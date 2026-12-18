package com.frozenheart.backend.modules.media.job;

import com.frozenheart.backend.core.constant.Time;
import com.frozenheart.backend.modules.media.service.StorageReconciliationService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StorageReconciliationCronJob {
    private final StorageReconciliationService storage;

    @Scheduled(cron = "0 0 3 * * SUN", zone = Time.DEFAULT_TIMEZONE)
    public void runWeeklyStorageReconciliation() {
        storage.runWeeklyStorageReconciliation();
    }

    @Scheduled(cron = "0 30 3 * * *", zone = Time.DEFAULT_TIMEZONE)
    public void cleanStalePendingMedia() {
        storage.cleanStalePendingMedia();
    }
}
