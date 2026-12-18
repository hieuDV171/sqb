package com.frozenheart.backend.modules.notification.service;

import com.frozenheart.backend.core.entity.socialinteraction.Comment;
import com.frozenheart.backend.core.entity.socialinteraction.Friendship;

public interface SocialNotificationService {
    void requested(Friendship row);

    void accepted(Friendship row);

    void withdraw(Friendship row);

    void relationshipChanged(long first, long second);

    void blocked(long first, long second);

    record CommentCreated(Comment comment) {}

    record VisibilityChanged(String type, long id) {}
}
