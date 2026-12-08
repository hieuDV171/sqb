package com.frozenheart.backend.modules.gamification.dto;

import java.util.List;

public record LeaderboardSearchResponse(List<LeaderboardEntryDto> entries, String nextCursor) {}
