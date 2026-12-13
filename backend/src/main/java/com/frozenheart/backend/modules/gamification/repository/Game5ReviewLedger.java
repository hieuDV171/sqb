package com.frozenheart.backend.modules.gamification.repository;

import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.exception.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class Game5ReviewLedger {
    private final JdbcClient jdbc;

    public record State(boolean reporterRewarded, boolean questionProcessed) {}

    @Transactional(propagation = Propagation.MANDATORY)
    public State lockAndRead(long questionId, long reporterId) {
        // Lock the question, not a single report. Distinct reporters share the author's penalty.
        jdbc.sql("SELECT id FROM questions WHERE id = :question FOR NO KEY UPDATE")
                .param("question", questionId).query(Long.class).optional()
                .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND));

        // Separate READ COMMITTED statement sees the previous reviewer's commit, even across semesters.
        return jdbc.sql("""
                SELECT count(*) FILTER (WHERE reason = 'GAME_5_REPORT_ERROR_APPROVED'
                                          AND user_id = :reporter) > 0 AS rewarded,
                       count(*) > 0 AS processed
                FROM point_histories
                WHERE target_type = 'QUESTION' AND target_id = :question
                  AND reason IN ('GAME_5_REPORT_ERROR_APPROVED', 'GAME_5_QUESTION_ERROR_PENALTY')
                """).param("question", questionId).param("reporter", reporterId)
                .query((rs, row) -> new State(rs.getBoolean("rewarded"), rs.getBoolean("processed"))).single();
    }
}
