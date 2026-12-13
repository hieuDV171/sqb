package com.frozenheart.backend.modules.notification.repository;

import com.frozenheart.backend.core.dto.event.PushNotificationEvent;
import com.frozenheart.backend.core.entity.notification.NotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Group before applying the cursor. A shared read timestamp closes exactly one batch per bucket. */
@Repository
@RequiredArgsConstructor
public class NotificationInbox {
    private final JdbcClient jdbc;

    public record Item(long id, Long secondActor, int actors, int events) {}
    public record Recipient(long id, Long sessionId) {}

    private static final String TARGETS = """
            LEFT JOIN posts p ON c.target_type = 'POST' AND p.id = c.target_id
            LEFT JOIN questions q ON c.target_type = 'QUESTION' AND q.id = c.target_id
            LEFT JOIN sessions s ON s.id = CASE WHEN c.target_type = 'SESSION' THEN c.target_id ELSE q.session_id END
            """;

    // Apply the same access checks on creation, inbox refresh and opening a comment.
    private static final String CAN_VIEW = """
            c.deleted_at IS NULL AND c.moderation_action_id IS NULL AND (
              (p.id IS NOT NULL AND p.deleted_at IS NULL AND p.moderation_action_id IS NULL
               AND (v.role = 'ADMIN' OR v.id = p.poster_id OR (
                 (p.post_type IS DISTINCT FROM 'LEARNING_VIDEO' OR EXISTS (
                   SELECT 1 FROM user_course_classes e JOIN course_classes cc ON cc.id = e.course_class_id
                   WHERE e.user_id = v.id AND cc.subject_id = p.subject_id))
                 AND NOT EXISTS (SELECT 1 FROM user_blocks b WHERE
                   (b.blocker_id = v.id AND b.blocked_id = p.poster_id) OR
                   (b.blocked_id = v.id AND b.blocker_id = p.poster_id))
                 AND (p.poster_id IS NULL OR p.visibility IS NULL OR p.visibility = 'PUBLIC'
                   OR (p.visibility = 'FRIENDS' AND EXISTS (
                     SELECT 1 FROM friendships f WHERE f.status = 'ACCEPTED' AND
                       ((f.sender_id = v.id AND f.receiver_id = p.poster_id)
                        OR (f.receiver_id = v.id AND f.sender_id = p.poster_id)))))
               )))
              OR (s.id IS NOT NULL AND (s.proposer_id = v.id OR
                (s.status = 'RESOLVED' AND (q.id IS NULL OR q.status = 'APPROVED'))))
            )
            """;

    private static final String ACTIVE_AND_UNBLOCKED = """
            v.active AND (v.suspended_until IS NULL OR v.suspended_until <= now())
            AND a.active AND (a.suspended_until IS NULL OR a.suspended_until <= now())
            AND NOT EXISTS (SELECT 1 FROM user_blocks b WHERE
              (b.blocker_id = v.id AND b.blocked_id = a.id) OR (b.blocker_id = a.id AND b.blocked_id = v.id))
            """;

    private static final String ALLOWED = ACTIVE_AND_UNBLOCKED + " AND v.id <> a.id ";

    public Optional<Recipient> recipient(long comment) {
        return jdbc.sql("""
                SELECT v.id, s.id AS session_id FROM comments c
                LEFT JOIN comments parent ON parent.id = c.parent_comment_id
                """ + TARGETS + """
                JOIN users a ON a.id = c.user_id
                JOIN users v ON v.id = CASE
                  WHEN c.parent_comment_id IS NOT NULL THEN parent.user_id
                  WHEN p.post_type IN ('SOCIAL_POST','LEARNING_VIDEO') THEN p.poster_id
                  WHEN c.target_type IN ('QUESTION','SESSION') THEN s.proposer_id END
                WHERE c.id = :comment AND
                """ + ALLOWED + " AND " + CAN_VIEW)
                .param("comment", comment)
                .query((rs, i) -> new Recipient(rs.getLong("id"), rs.getObject("session_id", Long.class))).optional();
    }

    public boolean canOpen(long viewer, long comment) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM comments c " + TARGETS + """
                JOIN users a ON a.id = c.user_id JOIN users v ON v.id = :viewer
                WHERE c.id = :comment AND
                """ + ACTIVE_AND_UNBLOCKED + " AND " + CAN_VIEW + ")")
                .param("viewer", viewer).param("comment", comment).query(Boolean.class).single();
    }

    private static final String VISIBLE_EVENTS = """
            SELECT n.id, n.type, n.receiver_id, n.actor_id, n.read_at, n.creadted_at,
                   coalesce(n.metadata->>'bucket', 'single:' || n.id) AS bucket
            FROM notifications n
            LEFT JOIN users v ON v.id = n.receiver_id
            LEFT JOIN users a ON a.id = n.actor_id
            LEFT JOIN comments c ON c.id = cast(n.metadata->>'source' AS bigint)
            """ + TARGETS;

    private static final String ELIGIBLE = ALLOWED + """
              AND (n.type IN ('FRIEND_REQUEST','FRIEND_ACCEPTED') OR (c.id IS NOT NULL AND
            """ + CAN_VIEW + ")) ";

    private static final String VISIBLE = VISIBLE_EVENTS + """
            WHERE n.receiver_id = :viewer AND n.metadata->>'withdrawn' IS DISTINCT FROM 'true'
              AND (n.metadata->>'bucket' IS NULL OR (
            """ + ELIGIBLE + ")) ";

    public List<Item> page(long viewer, long cursor, int limit) {
        return jdbc.sql("WITH visible AS (" + VISIBLE + """
                ), actors AS (
                  SELECT bucket, read_at, actor_id, max(id) AS latest, count(*) AS events
                  FROM visible GROUP BY bucket, read_at, actor_id
                )
                SELECT max(latest) AS id, (array_agg(actor_id ORDER BY latest DESC))[2] AS second_actor,
                       count(*) AS actors, sum(events) AS events
                FROM actors GROUP BY bucket, read_at HAVING max(latest) < :cursor
                ORDER BY id DESC LIMIT :limit
                """).param("viewer", viewer).param("cursor", cursor).param("limit", limit)
                .query((rs, i) -> new Item(rs.getLong("id"), rs.getObject("second_actor", Long.class),
                        rs.getInt("actors"), rs.getInt("events"))).list();
    }

    public int unread(long viewer) {
        return jdbc.sql("SELECT count(DISTINCT bucket) FROM (" + VISIBLE + " AND n.read_at IS NULL) visible")
                .param("viewer", viewer).query(Integer.class).single();
    }

    public void lockReader(long viewer) {
        jdbc.sql("SELECT id FROM users WHERE id = :viewer FOR NO KEY UPDATE")
                .param("viewer", viewer).query(Long.class).single();
    }

    public record ReadState(long receiverId, String bucket, Instant readAt) {}

    // Read the grouping key from the same JSONB value used by the list and bulk update.
    public Optional<ReadState> readState(long id) {
        return jdbc.sql("""
                SELECT receiver_id, metadata->>'bucket' AS bucket, read_at
                FROM notifications WHERE id = :id
                """).param("id", id).query((rs, i) -> {
                    Timestamp read = rs.getTimestamp("read_at");
                    return new ReadState(rs.getLong("receiver_id"), rs.getString("bucket"),
                            read == null ? null : read.toInstant());
                }).optional();
    }

    public int readThrough(long viewer, long id, String bucket, Instant now) {
        return jdbc.sql("""
                UPDATE notifications SET read_at = :now
                WHERE receiver_id = :viewer AND id <= :id AND read_at IS NULL
                  AND (id = :id OR metadata->>'bucket' = :bucket)
                  AND EXISTS (SELECT 1 FROM (""" + VISIBLE + """
                      ) current_event WHERE current_event.id = :id AND current_event.read_at IS NULL)
                """).param("viewer", viewer).param("id", id).param("bucket", bucket)
                .param("now", Timestamp.from(now)).update();
    }

    public void withdrawRequest(long sender, long receiver) {
        jdbc.sql("""
                UPDATE notifications SET metadata = coalesce(metadata, '{}'::jsonb) || jsonb_build_object('withdrawn', true)
                WHERE receiver_id = :receiver AND actor_id = :sender AND type = 'FRIEND_REQUEST'
                  AND metadata->>'withdrawn' IS DISTINCT FROM 'true'
                """)
                .param("sender", sender).param("receiver", receiver).update();
    }

    public List<Long> affected(String type, long id) {
        return jdbc.sql("""
                SELECT DISTINCT n.receiver_id FROM notifications n
                JOIN comments c ON c.id = cast(n.metadata->>'source' AS bigint)
                WHERE (:type = 'COMMENT' AND c.id = :id) OR (c.target_type = :type AND c.target_id = :id)
                """).param("type", type).param("id", id).query(Long.class).list();
    }

    // One worker per cluster. Claim once before publishing, including suppressed attempts,
    // so reconnecting or finishing quiet hours never replays a burst.
    public List<PushNotificationEvent.Delivery> claimPushes() {
        if (!jdbc.sql("SELECT pg_try_advisory_xact_lock(82411, 1)").query(Boolean.class).single()) return List.of();
        return jdbc.sql("""
                WITH candidates AS (
                """ + VISIBLE_EVENTS + """
                WHERE n.type IN ('FRIEND_REQUEST','FRIEND_ACCEPTED','COMMENT_REPLY','NEW_COMMENT') AND n.read_at IS NULL
                  AND n.metadata->>'pending' = 'true' AND n.metadata->>'withdrawn' IS DISTINCT FROM 'true'
                  AND n.creadted_at > now() - interval '5 minutes' AND
                """ + ELIGIBLE + """
                ), batches AS (
                    SELECT receiver_id, bucket, type, max(id) AS latest
                    FROM candidates GROUP BY receiver_id, bucket, type
                    HAVING min(creadted_at) <= now() - interval '60 seconds'
                    ORDER BY latest LIMIT 200
                ), recent AS (
                    SELECT receiver_id, metadata->>'bucket' AS bucket, cast(metadata->>'pushed' AS bigint) AS sent
                    FROM notifications WHERE receiver_id IN (SELECT receiver_id FROM batches)
                      AND creadted_at > now() - interval '66 minutes'
                      AND cast(metadata->>'pushed' AS bigint) > extract(epoch FROM now()) - 3600
                ), allowed AS (
                    SELECT b.*, row_number() OVER (PARTITION BY receiver_id ORDER BY latest DESC) AS position
                    FROM batches b LEFT JOIN user_push_settings prefs ON prefs.user_id = b.receiver_id
                    WHERE CASE b.type
                        WHEN 'NEW_COMMENT' THEN prefs.preferences->>'comments' = 'true'
                        WHEN 'COMMENT_REPLY' THEN prefs.preferences->>'replies' IS DISTINCT FROM 'false'
                        WHEN 'FRIEND_REQUEST' THEN prefs.preferences->>'invitations' IS DISTINCT FROM 'false'
                        WHEN 'FRIEND_ACCEPTED' THEN prefs.preferences->>'acceptances' IS DISTINCT FROM 'false'
                        ELSE false END
                    AND NOT EXISTS (SELECT 1 FROM recent r WHERE r.receiver_id = b.receiver_id
                        AND r.bucket = b.bucket AND r.sent > extract(epoch FROM now()) - 900)
                ), selected AS (
                    SELECT latest FROM allowed a WHERE position <= 3 -
                        (SELECT count(*) FROM recent r WHERE r.receiver_id = a.receiver_id)
                ), claimed AS (
                    UPDATE notifications n SET metadata = (n.metadata - 'pending') ||
                        CASE WHEN n.id IN (SELECT latest FROM selected)
                             THEN jsonb_build_object('pushed', cast(extract(epoch FROM now()) AS bigint))
                             ELSE '{}'::jsonb END
                    FROM candidates c JOIN batches b USING (receiver_id, bucket, type)
                    WHERE n.id = c.id AND n.read_at IS NULL AND n.metadata->>'withdrawn' IS DISTINCT FROM 'true'
                    RETURNING n.id, n.type, n.receiver_id, n.target_url
                )
                SELECT * FROM claimed WHERE id IN (SELECT latest FROM selected)
                """).query((rs, i) -> {
                    var type = NotificationType.valueOf(rs.getString("type"));
                    String body = switch (type) {
                        case FRIEND_REQUEST -> "Bạn có lời mời kết bạn mới";
                        case FRIEND_ACCEPTED -> "Lời mời kết bạn của bạn đã được chấp nhận";
                        case NEW_COMMENT -> "Bạn có bình luận mới";
                        case COMMENT_REPLY -> "Bạn có phản hồi mới";
                        default -> throw new IllegalStateException("Unexpected social push type: " + type);
                    };
                    return new PushNotificationEvent.Delivery(rs.getLong("id"), rs.getLong("receiver_id"),
                            "SQB", body, null, null, null, rs.getString("target_url"), type);
                }).list();
    }
}
