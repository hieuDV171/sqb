package com.frozenheart.backend.modules.notification;

import com.frozenheart.backend.modules.notification.repository.NotificationInbox;
import com.frozenheart.backend.modules.notification.service.SocialNotifications;
import com.frozenheart.backend.core.entity.notification.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SocialNotificationTest {
    @Test
    void summarizeDistinctActors() {
        var n = Notification.builder().type(NotificationType.NEW_COMMENT).targetType(NotificationTargetType.POST).build();
        assertEquals("An đã bình luận về bài viết của bạn", SocialNotifications.title(n, 1, "An", ""));
        assertEquals("An, Bình và 3 người khác đã bình luận về bài viết của bạn",
                SocialNotifications.title(n, 5, "An", "Bình"));
        n.setType(NotificationType.COMMENT_REPLY);
        assertEquals("An và Bình đã trả lời bình luận của bạn", SocialNotifications.title(n, 2, "An", "Bình"));
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "SQB_TEST_POSTGRES", matches = "jdbc:postgresql://127[.]0[.]0[.]1:.*")
    void postgresInbox() throws Exception {
        try (var source = new SingleConnectionDataSource(System.getenv("SQB_TEST_POSTGRES"), true)) {
            var db = JdbcClient.create(source);
            var inbox = new NotificationInbox(db);
            db.sql("""
                    CREATE TEMP TABLE users(id bigint, active boolean default true, suspended_until timestamptz, role text default 'STUDENT');
                    CREATE TEMP TABLE user_push_settings(user_id bigint, preferences jsonb);
                    CREATE TEMP TABLE user_blocks(blocker_id bigint, blocked_id bigint);
                    CREATE TEMP TABLE friendships(sender_id bigint, receiver_id bigint, status text);
                    CREATE TEMP TABLE course_classes(id bigint, subject_id bigint);
                    CREATE TEMP TABLE user_course_classes(course_class_id bigint, user_id bigint);
                    CREATE TEMP TABLE posts(id bigint, poster_id bigint, post_type text, visibility text,
                        deleted_at timestamptz, moderation_action_id bigint, subject_id bigint);
                    CREATE TEMP TABLE sessions(id bigint, proposer_id bigint, status text);
                    CREATE TEMP TABLE questions(id bigint, session_id bigint, status text);
                    CREATE TEMP TABLE comments(id bigint, user_id bigint, parent_comment_id bigint, target_type text,
                        target_id bigint, deleted_at timestamptz, moderation_action_id bigint);
                    CREATE TEMP TABLE notifications(id bigint, receiver_id bigint, actor_id bigint, type text,
                        metadata jsonb, read_at timestamptz, creadted_at timestamptz default now(), target_url text, target_id bigint);
                    INSERT INTO users(id) VALUES (1),(2),(3),(4);
                    INSERT INTO posts VALUES (1,1,'SOCIAL_POST','PUBLIC'),(2,1,'LEADERBOARD_HONOR','PUBLIC');
                    INSERT INTO sessions VALUES (1,1,'RESOLVED');
                    INSERT INTO questions VALUES (4,1,'APPROVED');
                    INSERT INTO comments VALUES (1,2,null,'POST',1),(2,3,null,'POST',1),(3,2,null,'POST',1),
                        (4,1,3,'POST',1),(5,4,4,'POST',1),(6,4,5,'POST',1),(7,3,null,'POST',2),
                        (8,2,null,'QUESTION',4),(9,1,null,'SESSION',1),(10,2,null,'SESSION',1);
                    INSERT INTO notifications(id,receiver_id,actor_id,type,metadata)
                        SELECT id,1,user_id,'NEW_COMMENT',jsonb_build_object('bucket','POST:1','source',id)
                        FROM comments WHERE id <= 3;
                    INSERT INTO notifications VALUES (4,1,2,'FRIEND_REQUEST','{"bucket":"requests"}'),
                        (5,1,3,'FRIEND_REQUEST','{"bucket":"requests"}'),(6,1,null,'EARNED_BADGE',null);
                    """).update();
            var contextSql = com.frozenheart.backend.modules.socialinteraction.repository.CommentRepository.class
                    .getMethod("contextIds", Long.class, Long.class)
                    .getAnnotation(org.springframework.data.jpa.repository.Query.class).value();
            assertEquals(List.of(3L,4L,5L), db.sql(contextSql).param("viewer",1L).param("id",5L)
                    .query(Long.class).list());
            assertEquals(1, inbox.recipient(1).orElseThrow().id());
            assertEquals(2, inbox.recipient(4).orElseThrow().id());
            assertEquals(1, inbox.recipient(5).orElseThrow().id());
            assertTrue(inbox.recipient(6).isEmpty());
            assertTrue(inbox.recipient(7).isEmpty());
            assertEquals(1, inbox.recipient(8).orElseThrow().id());
            assertTrue(inbox.recipient(9).isEmpty());
            assertEquals(1, inbox.recipient(10).orElseThrow().id());
            assertTrue(inbox.canOpen(1, 3));
            assertEquals(3, inbox.unread(1));
            assertEquals(List.of(6L,5L), inbox.page(1,100,2).stream().map(NotificationInbox.Item::id).toList());
            assertEquals(List.of(new NotificationInbox.Item(3L,3L,2,3)), inbox.page(1,5,20));
            inbox.readThrough(1,2,"POST:1",Instant.now());
            assertEquals(4, inbox.page(1,100,20).size());
            assertEquals(3, inbox.unread(1));
            inbox.lockReader(1);
            inbox.readThrough(1,6,null,Instant.now());
            assertEquals(2, inbox.unread(1));
            inbox.withdrawRequest(3,1);
            inbox.readThrough(1,5,"requests", Instant.now());
            assertEquals(2, inbox.unread(1));
            inbox.withdrawRequest(2,1);
            db.sql("UPDATE notifications SET id=5, metadata=jsonb_build_object('bucket','requests') WHERE id=5").update();
            assertEquals(1, inbox.page(1,6,10).getFirst().actors());
            db.sql("UPDATE comments SET moderation_action_id = 9 WHERE id = 3").update();
            assertEquals(1, inbox.unread(1));
            db.sql("INSERT INTO user_blocks VALUES (3,1)").update();
            assertEquals(0, inbox.unread(1));
            assertFalse(inbox.canOpen(1,2));
            assertEquals(List.of(1L), inbox.affected("POST",1));
            db.sql("""
                    INSERT INTO notifications VALUES
                    (7,1,2,'FRIEND_REQUEST','{"bucket":"requests","pending":true}',null,now() - interval '80 seconds'),
                    (8,1,4,'FRIEND_REQUEST','{"bucket":"requests","pending":true}',null,now() - interval '10 seconds');
                    """).update();
            db.sql("""
                    INSERT INTO user_push_settings VALUES (4,'{"invitations":false}');
                    INSERT INTO notifications VALUES
                    (10,4,2,'FRIEND_REQUEST','{"bucket":"requests","pending":true}',null,now() - interval '80 seconds')
                    """).update();
            var deliveries = inbox.claimPushes();
            assertEquals(1, deliveries.size());
            assertEquals(8L, deliveries.getFirst().notificationId());
            assertTrue(inbox.claimPushes().isEmpty());
            db.sql("""
                    INSERT INTO notifications VALUES
                    (9,1,2,'FRIEND_REQUEST','{"bucket":"requests","pending":true}',null,now() - interval '70 seconds')
                    """).update();
            assertTrue(inbox.claimPushes().isEmpty());
            db.sql("""
                    INSERT INTO user_push_settings VALUES (1,'{"invitations":false}');
                    INSERT INTO notifications
                    SELECT 10+i,1,2,'COMMENT_REPLY',
                      jsonb_build_object('bucket','reply:' || i,'source',1,'pending',true),
                      null, now()-interval '75 seconds'
                    FROM generate_series(1,5) i
                    """).update();
            assertEquals(2, inbox.claimPushes().size());
            assertTrue(inbox.claimPushes().isEmpty());
        }
    }
}
