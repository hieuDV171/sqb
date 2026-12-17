package com.frozenheart.backend.modules.session.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.frozenheart.backend.core.entity.session.Question;
import com.frozenheart.backend.core.entity.session.QuestionDifficulty;
import com.frozenheart.backend.core.entity.session.QuestionStatus;

@Repository
public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findBySessionId(Long sessionId);

    @Query(value = "SELECT id FROM questions WHERE id = :id FOR NO KEY UPDATE", nativeQuery = true)
    Optional<Long> lockBankQuestion(@Param("id") Long id);

    List<Question> findBySessionIdIn(List<Long> sessionIds);

    @Query("""
            SELECT DISTINCT q.session.id FROM Question q JOIN q.session s
            WHERE s.status IN ('PENDING', 'REVIEWING') AND q.status = 'PENDING'
              AND (q.duplicateCheckStatus IS NULL OR q.duplicateCheckStatus = 'PENDING'
                OR (q.duplicateCheckStatus = 'RETRY' AND q.duplicateCheckNextAttemptAt <= :now))
            ORDER BY q.session.id
            """)
    List<Long> findDuplicateCheckSessions(@Param("now") Instant now, org.springframework.data.domain.Pageable pageable);

    @Query("SELECT DISTINCT q.session.id FROM Question q WHERE q.id IN :ids AND q.session IS NOT NULL")
    List<Long> findSessionIdsForReview(@Param("ids") List<Long> ids);

    @Query("""
            SELECT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc
            JOIN FETCH cc.subject LEFT JOIN FETCH s.proposer LEFT JOIN FETCH q.ownedMedias
            WHERE q.id = :id AND s.status = 'RESOLVED'
              AND (q.status = 'APPROVED' OR (q.status = 'REJECTED' AND q.rejectionCode = 'ERROR_REPORT_CONFIRMED'))
              AND (:lecturerId IS NULL OR cc.lecturer.id = :lecturerId)
            """)
    Optional<Question> findForErrorReview(@Param("id") Long id, @Param("lecturerId") Long lecturerId);

    interface SearchPracticeTarget {
        Long getQuestionId();
        Long getSessionId();
        boolean getConfirmedError();
    }

    @Query("""
            SELECT q.id AS questionId, s.id AS sessionId,
                   CASE WHEN q.status = 'REJECTED' AND q.rejectionCode = 'ERROR_REPORT_CONFIRMED'
                        THEN true ELSE false END AS confirmedError
            FROM Question q JOIN q.session s
            WHERE q.id IN :ids AND s.status = 'RESOLVED' AND q.status IN ('APPROVED', 'REJECTED')
            """)
    List<SearchPracticeTarget> findSearchPracticeTargets(@Param("ids") List<Long> ids);

    @Query("""
            SELECT q FROM Question q
            LEFT JOIN FETCH q.ownedMedias
            LEFT JOIN FETCH q.topic
            WHERE q.session.id = :sessionId
            ORDER BY q.displayOrder ASC
            """)
    List<Question> findQuestionsBySessionId(@Param("sessionId") Long sessionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc JOIN FETCH cc.subject WHERE q.id = :questionId")
    Optional<Question> findByIdForFeedback(@Param("questionId") Long questionId);

    @Modifying
    @Query("UPDATE Question q SET q.reactCount = COALESCE(q.reactCount, 0) + :delta WHERE q.id = :questionId")
    void incrementReactCount(@Param("questionId") Long questionId, @Param("delta") int delta);

    @Modifying
    @Query("UPDATE Question q SET q.commentCount = COALESCE(q.commentCount, 0) + :delta WHERE q.id = :questionId")
    void incrementCommentCount(@Param("questionId") Long questionId, @Param("delta") int delta);

    @Modifying
    @Query("UPDATE Question q SET q.avgRating = :avgRating, q.ratingCount = :ratingCount WHERE q.id = :questionId")
    void updateRatingStats(@Param("questionId") Long questionId, @Param("avgRating") double avgRating,
            @Param("ratingCount") int ratingCount);

    @Query("SELECT q FROM Question q JOIN FETCH q.session WHERE q.id = :questionId")
    Optional<Question> findByIdFetchSession(@Param("questionId") Long questionId);

    @Query("SELECT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc JOIN FETCH cc.subject JOIN FETCH cc.semester LEFT JOIN FETCH cc.lecturer LEFT JOIN FETCH s.proposer LEFT JOIN FETCH q.topic LEFT JOIN FETCH q.ownedMedias WHERE q.id = :questionId")
    Optional<Question> findByIdFetchSessionAndCourseClass(@Param("questionId") Long questionId);

    @Query("SELECT DISTINCT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc JOIN FETCH cc.subject sub JOIN FETCH cc.semester LEFT JOIN FETCH q.topic t LEFT JOIN FETCH q.ownedMedias WHERE s.status = 'RESOLVED' AND q.status IN ('APPROVED', 'REJECTED')")
    List<Question> findAllReviewedQuestionsForSearch();

    @Query("SELECT DISTINCT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc JOIN FETCH cc.subject sub JOIN FETCH cc.semester LEFT JOIN FETCH q.topic t LEFT JOIN FETCH q.ownedMedias WHERE q.id = :id")
    Optional<Question> findByIdFetchDetailsForSearch(@Param("id") Long id);

    @Query("SELECT DISTINCT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc JOIN FETCH cc.subject sub JOIN FETCH cc.semester LEFT JOIN FETCH q.topic t LEFT JOIN FETCH q.ownedMedias WHERE q.id IN :ids")
    List<Question> findByIdInFetchDetailsForSearch(@Param("ids") List<Long> ids);

    @Query("SELECT DISTINCT q FROM Question q LEFT JOIN FETCH q.session s LEFT JOIN FETCH s.courseClass cc LEFT JOIN FETCH cc.subject LEFT JOIN FETCH cc.semester LEFT JOIN FETCH cc.lecturer LEFT JOIN FETCH s.proposer LEFT JOIN FETCH q.topic WHERE q.id IN :ids")
    List<Question> findByIdInFetchSessionCourseClassAndProposer(@Param("ids") List<Long> ids);

    interface SubjectBankSize {
        Long getSubjectId();
        long getQuestionCount();
    }

    @Query("""
            SELECT cc.subject.id AS subjectId, COUNT(q) AS questionCount
            FROM Question q JOIN q.session s JOIN s.courseClass cc
            WHERE cc.subject.id IN :subjectIds AND q.status = 'APPROVED' AND s.status = 'RESOLVED'
            GROUP BY cc.subject.id
            """)
    List<SubjectBankSize> countApprovedBankQuestionsBySubjects(@Param("subjectIds") Collection<Long> subjectIds);

    @Query("""
            SELECT DISTINCT q FROM Question q JOIN q.session s
            LEFT JOIN FETCH q.ownedMedias
            WHERE s.courseClass.semester.id = :semesterId AND q.status = 'APPROVED' AND s.status = 'RESOLVED'
            """)
    List<Question> findFinalizedApprovedQuestionsFetchMedias(@Param("semesterId") Long semesterId);

    @Query("SELECT q.id FROM Question q WHERE q.status != 'APPROVED'")
    List<Long> findNonApprovedQuestionIds();

    @Query("SELECT DISTINCT q FROM Question q LEFT JOIN FETCH q.ownedMedias WHERE q.id IN :ids")
    List<Question> findByIdInFetchMedias(@Param("ids") List<Long> ids);

    @Query("SELECT DISTINCT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc JOIN FETCH cc.subject sub JOIN FETCH cc.semester LEFT JOIN FETCH q.ownedMedias WHERE sub.id = :subjectId ORDER BY q.id ASC")
    List<Question> findAllBySubjectIdForExport(@Param("subjectId") Long subjectId);

    @Query("SELECT DISTINCT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc JOIN FETCH cc.subject sub JOIN FETCH cc.semester LEFT JOIN FETCH q.topic t LEFT JOIN FETCH q.ownedMedias WHERE sub.id = :subjectId AND q.status = 'APPROVED' AND s.status = 'RESOLVED'")
    List<Question> findApprovedBySubjectId(@Param("subjectId") Long subjectId);

    interface ExamBankCount {
        Long getTopicId();
        QuestionDifficulty getDifficulty();
        long getQuestionCount();
    }

    @Query("""
            SELECT t.id AS topicId, q.difficulty AS difficulty, COUNT(q) AS questionCount
            FROM Question q LEFT JOIN q.topic t
            WHERE q.session.courseClass.subject.id = :subjectId
              AND q.status = 'APPROVED' AND q.session.status = 'RESOLVED'
            GROUP BY t.id, q.difficulty
            """)
    List<ExamBankCount> countExamBankByTopicAndDifficulty(@Param("subjectId") Long subjectId);

    @Query("""
            SELECT DISTINCT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc
            JOIN FETCH cc.subject LEFT JOIN FETCH cc.lecturer LEFT JOIN FETCH q.ownedMedias
            WHERE q.id IN :ids
              AND (s.id = :sessionId OR (cc.subject.id = :subjectId AND s.status = 'RESOLVED'
                AND (q.status = 'APPROVED' OR (q.status = 'REJECTED' AND q.rejectionCode = 'ERROR_REPORT_CONFIRMED'))))
            """)
    List<Question> findReviewableDuplicateMatches(@Param("ids") List<Long> ids, @Param("sessionId") Long sessionId,
                                                  @Param("subjectId") Long subjectId);

    @Query("""
            SELECT DISTINCT q FROM Question q JOIN FETCH q.session s JOIN FETCH s.courseClass cc
            JOIN FETCH cc.subject sub LEFT JOIN FETCH q.topic LEFT JOIN FETCH q.ownedMedias
            WHERE sub.id IN :subjectIds AND q.status = 'APPROVED'
            """)
    List<Question> findApprovedForAutoReview(@Param("subjectIds") List<Long> subjectIds);

    @Query("SELECT COUNT(q) FROM Question q WHERE q.session.proposer.id = :userId AND q.session.courseClass.subject.id = :subjectId AND q.status = 'APPROVED' AND q.session.status = 'RESOLVED'")
    long countApprovedQuestionsByUserAndSubject(@Param("userId") Long userId, @Param("subjectId") Long subjectId);

}
