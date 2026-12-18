package com.frozenheart.backend.modules.session.scheduler;

import com.frozenheart.backend.core.constant.Time;
import com.frozenheart.backend.modules.session.service.AutomatedReview;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AiAutomatedReviewScheduler {
    private final AutomatedReview review;

    @Scheduled(cron = "0 0 2 * * *", zone = Time.DEFAULT_TIMEZONE) // Chạy hàng ngày vào lúc 2:00 AM (Asia/Ho_Chi_Minh)
    public void runAutomatedFallbackReviewWorkflow() {
        review.runAutomatedFallbackReviewWorkflow();
    }
}
