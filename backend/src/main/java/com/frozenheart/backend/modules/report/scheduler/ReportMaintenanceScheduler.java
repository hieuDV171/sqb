package com.frozenheart.backend.modules.report.scheduler;

import com.frozenheart.backend.core.constant.Time;
import com.frozenheart.backend.modules.report.service.ModerationPostSync;
import com.frozenheart.backend.modules.report.service.ReportEvidenceRetention;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReportMaintenanceScheduler {
    private final ModerationPostSync posts;
    private final ReportEvidenceRetention evidence;

    @Scheduled(fixedDelayString = "PT1M")
    public void retry() {
        posts.retry();
    }

    @Scheduled(cron = "0 15 * * * *", zone = Time.DEFAULT_TIMEZONE)
    public void clean() {
        evidence.clean();
    }
}
