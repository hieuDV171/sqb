package com.frozenheart.backend.persistence.gamification;

import java.time.Instant;

public interface LeaderboardAggregation {

    Long getUserId();

    Double getTotalPoints();

    Instant getLastEventTime();

}
