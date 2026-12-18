package com.frozenheart.backend.modules.gamification.listener;

import com.frozenheart.backend.core.dto.event.PointAddedEvent;
import com.frozenheart.backend.modules.gamification.service.LeaderboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class LeaderboardListener {
    private final LeaderboardService leaderboard;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handlePointAddedEvent(PointAddedEvent event) {
        leaderboard.handlePointAddedEvent(event);
    }
}
