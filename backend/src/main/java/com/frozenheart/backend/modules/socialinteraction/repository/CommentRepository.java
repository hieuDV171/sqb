package com.frozenheart.backend.modules.socialinteraction.repository;

import com.frozenheart.backend.core.entity.socialinteraction.Comment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    @Query(value = """
            WITH RECURSIVE branch AS (
                SELECT id, parent_comment_id, target_type, target_id, 0 AS depth FROM comments WHERE id = :id
                UNION ALL
                SELECT c.id, c.parent_comment_id, c.target_type, c.target_id, b.depth + 1
                FROM branch b JOIN comments c ON c.id = b.parent_comment_id
                  AND c.target_type = b.target_type AND c.target_id = b.target_id
                WHERE b.depth < 63
            )
            SELECT b.id FROM branch b
            JOIN comments c ON c.id = b.id
            WHERE NOT EXISTS (
                SELECT 1 FROM user_blocks x WHERE
                (x.blocker_id = :viewer AND x.blocked_id = c.user_id) OR
                (x.blocked_id = :viewer AND x.blocker_id = c.user_id)
            )
            ORDER BY depth DESC
            """, nativeQuery = true)
    List<Long> contextIds(@Param("id") Long id, @Param("viewer") Long viewer);

    @Query("select c from Comment c left join fetch c.user where c.id in :ids")
    List<Comment> contextRows(@Param("ids") List<Long> ids);

    @EntityGraph(attributePaths = {"user", "parentComment"})
    Optional<Comment> findByIdAndDeletedAtIsNull(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Comment c WHERE c.id = :id")
    Optional<Comment> findForModeration(@Param("id") Long id);

    @EntityGraph(attributePaths = {"user"})
    List<Comment> findByTargetTypeAndTargetIdAndParentCommentIsNullAndIdLessThanOrderByIdDesc(
            String targetType, Long targetId, Long after, Pageable pageable);

    @EntityGraph(attributePaths = {"user"})
    List<Comment> findByTargetTypeAndTargetIdAndParentCommentIsNullAndIdGreaterThanOrderByIdAsc(
            String targetType, Long targetId, Long after, Pageable pageable);

    @EntityGraph(attributePaths = {"user"})
    List<Comment> findByParentCommentIdAndTargetTypeAndTargetIdAndIdLessThanOrderByIdDesc(
            Long parentCommentId, String targetType, Long targetId, Long after, Pageable pageable);

    @EntityGraph(attributePaths = {"user"})
    List<Comment> findByParentCommentIdAndTargetTypeAndTargetIdAndIdGreaterThanOrderByIdAsc(
            Long parentCommentId, String targetType, Long targetId, Long after, Pageable pageable);

    interface ReplyPreview {
        Long getParentId();
        Long getCommentId();
        int getReplyCount();
        int getTotalReplies();
    }

    @Query(value = """
            WITH direct_replies AS (
                SELECT reply.id, reply.parent_comment_id, reply.target_type, reply.target_id,
                       reply.deleted_at IS NULL AND reply.moderation_action_id IS NULL AS active
                FROM comments reply JOIN comments parent ON parent.id = reply.parent_comment_id
                WHERE parent.id IN (:parentIds)
                    AND reply.target_type = parent.target_type AND reply.target_id = parent.target_id
            ),
            retained_branches AS (
                SELECT DISTINCT child.parent_comment_id
                FROM comments child JOIN direct_replies reply ON reply.id = child.parent_comment_id
                    AND reply.target_type = child.target_type AND reply.target_id = child.target_id
                WHERE NOT reply.active
            )
            SELECT parent_id AS "parentId", id AS "commentId", reply_count AS "replyCount",
                   total_replies AS "totalReplies"
            FROM (
                SELECT reply.parent_comment_id AS parent_id, reply.id,
                       row_number() OVER (PARTITION BY reply.parent_comment_id ORDER BY reply.id DESC) AS position,
                       count(*) FILTER (WHERE reply.active) OVER (PARTITION BY reply.parent_comment_id) AS reply_count,
                       count(*) OVER (PARTITION BY reply.parent_comment_id) AS total_replies
                FROM direct_replies reply LEFT JOIN retained_branches branch ON branch.parent_comment_id = reply.id
                WHERE reply.active OR branch.parent_comment_id IS NOT NULL
            ) ranked
            WHERE position <= :limit
            ORDER BY parent_id, id DESC
            """, nativeQuery = true)
    List<ReplyPreview> findReplyPreviews(@Param("parentIds") List<Long> parentIds, @Param("limit") int limit);

    @Query("SELECT c FROM Comment c LEFT JOIN FETCH c.user WHERE c.id IN :ids")
    List<Comment> findByIdInFetchUser(@Param("ids") List<Long> ids);
}
