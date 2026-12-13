package com.frozenheart.backend.modules.notification.service;

import com.frozenheart.backend.core.entity.notification.*;
import com.frozenheart.backend.core.entity.socialinteraction.Comment;
import com.frozenheart.backend.core.entity.socialinteraction.Friendship;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.modules.notification.repository.NotificationInbox;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

import static com.frozenheart.backend.core.entity.notification.NotificationType.*;

@Service
@RequiredArgsConstructor
public class SocialNotifications {
    @org.springframework.beans.factory.annotation.Value("${sqb.social.push-enabled:false}")
    private boolean socialTrial;

    private final NotificationInbox inbox;
    private final NotificationWriter writer;
    private final EntityManager entities;

    public record CommentCreated(Comment comment) {}
    public record VisibilityChanged(String type, long id) {}

    @EventListener
    public void refresh(VisibilityChanged event) {
        writer.changed(inbox.affected(event.type(), event.id()));
    }

    @EventListener
    public void comment(CommentCreated event) {
        Comment c = event.comment();
        // The shared visibility query runs via JDBC in the caller's transaction.
        entities.flush();
        inbox.recipient(c.getId()).ifPresent(recipient -> {
            Long parent = c.getParentComment() == null ? null : c.getParentComment().getId();
            var type = NotificationTargetType.valueOf(c.getTargetType());
            String bucket = parent == null ? type + ":" + c.getTargetId() : "reply:" + parent;
            String url = switch (type) {
                case POST -> "/posts/" + c.getTargetId() + "?";
                case SESSION -> "/sessions/" + recipient.sessionId() + "/practice?discussion=session&";
                case QUESTION -> "/sessions/" + recipient.sessionId() + "/practice?discussion=question&questionId="
                        + c.getTargetId() + "&";
                default -> throw new IllegalArgumentException("Unknown discussion target");
            };
            writer.create(Notification.builder()
                    .type(parent == null ? NEW_COMMENT : COMMENT_REPLY).category(NotificationCategory.SOCIAL)
                    .actor(c.getUser()).receiver(entities.getReference(User.class, recipient.id()))
                    .metadata(NotificationMetadata.builder().source(c.getId()).bucket(bucket).parentCommentId(parent)
                            .pending(parent != null && socialTrial).build())
                    .title(parent == null ? "Bình luận mới" : "Phản hồi mới").body("")
                    .targetType(type).targetId(c.getTargetId()).targetUrl(url + "commentId=" + c.getId())
                    .creadtedAt(c.getCreatedAt()).build());
        });
    }

    public void requested(Friendship row) {
        friendship(row.getSender(), row.getReceiver(), false);
    }

    public void accepted(Friendship row) {
        withdraw(row);
        friendship(row.getReceiver(), row.getSender(), true);
    }

    public void withdraw(Friendship row) {
        long receiver = row.getReceiver().getId();
        inbox.withdrawRequest(row.getSender().getId(), receiver);
        writer.changed(List.of(receiver));
    }

    public void relationshipChanged(long first, long second) {
        writer.changed(List.of(first, second));
    }

    public void blocked(long first, long second) {
        inbox.withdrawRequest(first, second);
        inbox.withdrawRequest(second, first);
        relationshipChanged(first, second);
    }

    private void friendship(User actor, User receiver, boolean accepted) {
        if (!receiver.isActive() || receiver.isSuspendedAt(Instant.now())) return;
        writer.create(Notification.builder()
                .type(accepted ? FRIEND_ACCEPTED : FRIEND_REQUEST).category(NotificationCategory.SOCIAL)
                .metadata(NotificationMetadata.builder().bucket(accepted ? "accepted:" + actor.getId() : "requests")
                        .pending(!accepted && socialTrial).build())
                .title(accepted ? "Bạn mới" : "Lời mời kết bạn").body("")
                .actor(actor).receiver(receiver).targetType(NotificationTargetType.USER)
                .targetId(accepted ? actor.getId() : null)
                .targetUrl(accepted ? "/users/" + actor.getId() : "/friends?tab=received")
                .creadtedAt(Instant.now()).build());
    }

    public static String title(Notification n, int actors, String first, String second) {
        String who = switch (actors) {
            case 1 -> first;
            case 2 -> first + " và " + second;
            default -> first + ", " + second + " và " + (actors - 2) + " người khác";
        };
        return who + switch (n.getType()) {
            case FRIEND_REQUEST -> " đã gửi cho bạn lời mời kết bạn";
            case FRIEND_ACCEPTED -> " đã chấp nhận lời mời kết bạn của bạn";
            case COMMENT_REPLY -> " đã trả lời bình luận của bạn";
            case NEW_COMMENT -> " đã bình luận về " + switch (n.getTargetType()) {
                case SESSION -> "bộ câu hỏi bạn đề xuất";
                case QUESTION -> "một câu trong bộ câu hỏi bạn đề xuất";
                default -> "bài viết của bạn";
            };
            default -> throw new IllegalArgumentException("Unknown social event");
        };
    }
}
