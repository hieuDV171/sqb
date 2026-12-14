package com.frozenheart.backend.modules.session.repository;

import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport;
import com.frozenheart.backend.core.entity.socialinteraction.UserRatingId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface QuestionErrorReportRepository extends JpaRepository<QuestionErrorReport, UserRatingId> {
    @Query("""
            SELECT r FROM QuestionErrorReport r
            WHERE r.id.userId = :userId AND r.id.ratedQuestionId IN :questionIds
            """)
    List<QuestionErrorReport> findOwnReports(@Param("userId") Long userId, @Param("questionIds") List<Long> questionIds);

    @Query("""
            SELECT r FROM QuestionErrorReport r WHERE r.id.ratedQuestionId = :questionId
            ORDER BY r.createdAt, r.id.userId
            """)
    List<QuestionErrorReport> findAllForQuestion(@Param("questionId") Long questionId);

    @Query(value = """
            SELECT DISTINCT target_id FROM point_histories WHERE target_type = 'QUESTION'
              AND reason = 'GAME_5_REPORT_ERROR_APPROVED' AND user_id = :userId AND target_id IN (:ids)
            """, nativeQuery = true)
    List<Long> rewardedQuestions(@Param("userId") Long userId, @Param("ids") List<Long> ids);
}
