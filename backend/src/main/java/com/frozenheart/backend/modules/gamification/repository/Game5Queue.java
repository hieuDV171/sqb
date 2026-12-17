package com.frozenheart.backend.modules.gamification.repository;

import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport.Status;
import com.frozenheart.backend.modules.gamification.dto.Game5.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class Game5Queue {
    private final JdbcClient jdbc;
    private static final int SIZE = 15;
    // Old reports have no status. Only an actual reward proves a prior decision.
    private static final String STATUS = """
            COALESCE(r.status, CASE WHEN EXISTS (
                SELECT 1 FROM point_histories p WHERE p.target_type = 'QUESTION'
                AND p.target_id = r.rated_question_id AND p.user_id = r.user_id
                AND p.reason = 'GAME_5_REPORT_ERROR_APPROVED'
            ) THEN 'CONFIRMED' ELSE 'PENDING' END)
            """;
    private static final String SOURCE = """
            FROM question_error_reports r JOIN questions q ON q.id = r.rated_question_id
            JOIN sessions s ON q.session_id = s.id JOIN course_classes c ON s.course_class_id = c.id
            JOIN subjects sub ON sub.id = c.subject_id
            WHERE s.status = 'RESOLVED'
            """;
    private static final String REVIEWABLE = SOURCE + """
            AND (q.status = 'APPROVED' OR (q.status = 'REJECTED' AND q.rejection_code = 'ERROR_REPORT_CONFIRMED'))
            AND (CAST(:teacher AS bigint) IS NULL OR c.lecturer_id = :teacher)
            """;

    public Counts counts(Long teacher) {
        return jdbc.sql("""
                SELECT count(*) FILTER (WHERE state = 'PENDING') AS pending,
                       count(*) FILTER (WHERE state = 'CONFIRMED') AS confirmed,
                       count(*) FILTER (WHERE state = 'REJECTED') AS rejected
                FROM (SELECT
                """ + STATUS + " AS state " + REVIEWABLE + ") reports")
                .param("teacher", teacher).query(Counts.class).single();
    }

    public Page<Group> groups(Long teacher, Status status, Long classId, String search, int page) {
        var items = jdbc.sql("""
                SELECT q.id AS question_id, sub.name AS subject_name, c.class_code, q.content,
                       count(*) AS report_count, max(coalesce(r.reviewed_at,r.updated_at,r.created_at)) AS last_activity,
                       coalesce(q.rejection_code = 'ERROR_REPORT_CONFIRMED', false) AS confirmed_error
                """ + REVIEWABLE + " AND " + STATUS + """
                = :state AND (CAST(:classId AS bigint) IS NULL OR c.id = :classId)
                AND (:keyword = '' OR strpos(lower(concat_ws(' ', q.content, s.title, s.session_code,
                    sub.name, sub.code, c.class_code)), lower(:keyword)) > 0)
                GROUP BY q.id, sub.name, c.class_code
                ORDER BY last_activity DESC NULLS LAST, q.id DESC LIMIT :size OFFSET :offset
                """).param("teacher", teacher).param("state", status.name()).param("classId", classId)
                .param("keyword", search.strip()).param("size", SIZE + 1).param("offset", (long) page * SIZE)
                .query(Group.class).list();
        return pageOf(items);
    }

    public Page<Submission> mine(long userId, int page) {
        var items = jdbc.sql("""
                SELECT q.id AS question_id, s.id AS session_id, sub.name AS subject_name, q.content,
                       r.description, coalesce(r.updated_at, r.created_at) AS submitted_at,
                """ + STATUS + " <> 'PENDING' AS reviewed " + SOURCE + """
                AND r.user_id = :userId
                AND r.report_source = 'GAME_5'
                ORDER BY submitted_at DESC NULLS LAST, q.id DESC LIMIT :size OFFSET :offset
                """).param("userId", userId).param("size", SIZE + 1).param("offset", (long) page * SIZE)
                .query(Submission.class).list();
        return pageOf(items);
    }

    private static <T> Page<T> pageOf(List<T> rows) {
        return new Page<>(rows.subList(0, Math.min(SIZE, rows.size())), rows.size() > SIZE);
    }
}
