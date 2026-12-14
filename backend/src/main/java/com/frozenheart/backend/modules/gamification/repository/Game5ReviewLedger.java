package com.frozenheart.backend.modules.gamification.repository;

import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.exception.AppException;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class Game5ReviewLedger {
    private final JdbcClient jdbc;

    public record State(Set<Long> rewarded, boolean questionProcessed) {}

    @Transactional(propagation = Propagation.MANDATORY)
    public State lockAndRead(long questionId) {
        // Lock the question, not a single report. Distinct reporters share the author's penalty.
        jdbc.sql("SELECT id FROM questions WHERE id = :question FOR NO KEY UPDATE")
                .param("question", questionId).query(Long.class).optional()
                .orElseThrow(() -> new AppException(ResponseCode.RESOURCE_NOT_FOUND));

        // Separate READ COMMITTED statement sees the previous reviewer's commit, even across semesters.
        return read(questionId);
    }

    public State read(long questionId) {
        record Entry(long userId, String reason) {}
        var entries = jdbc.sql("""
                SELECT DISTINCT user_id, reason FROM point_histories
                WHERE target_type = 'QUESTION' AND target_id = :question
                  AND reason IN ('GAME_5_REPORT_ERROR_APPROVED', 'GAME_5_QUESTION_ERROR_PENALTY')
                """).param("question", questionId)
                .query((rs, row) -> new Entry(rs.getLong("user_id"), rs.getString("reason"))).list();
        return new State(entries.stream().filter(e -> e.reason().equals("GAME_5_REPORT_ERROR_APPROVED"))
                        .map(Entry::userId).collect(Collectors.toSet()),
                !entries.isEmpty());
    }
}
