package com.frozenheart.backend.modules.gamification.service;

import com.frozenheart.backend.core.domain.gamification.LeaderboardPeriod;
import com.frozenheart.backend.core.dto.event.PointAddedEvent;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface LeaderboardService {

    void handlePointAddedEvent(PointAddedEvent event);

    void updateLeaderboard(Long userId, double addedPoints, List<String> leaderboardKeys);

    @Transactional
    void rebuildLeaderboard(LeaderboardPeriod period, Long subjectId);

    void rebuildLeaderboard(Long subjectId, Long semesterId, String leaderboardKey);

    void scheduleOldSemesterCleanup(Long oldSemesterId);
}
