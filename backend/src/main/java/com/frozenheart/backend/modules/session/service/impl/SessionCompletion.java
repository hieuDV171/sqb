package com.frozenheart.backend.modules.session.service.impl;

import com.frozenheart.backend.core.constant.Point;
import com.frozenheart.backend.core.entity.activityfeed.ActionType;
import com.frozenheart.backend.core.entity.activityfeed.ActivityFeedMetaData;
import com.frozenheart.backend.core.entity.activityfeed.ActivityFeedTargetType;
import com.frozenheart.backend.core.entity.post.Post;
import com.frozenheart.backend.core.entity.post.PostType;
import com.frozenheart.backend.core.entity.post.PostVisibility;
import com.frozenheart.backend.core.entity.prediction.PointHistoryReason;
import com.frozenheart.backend.core.entity.prediction.PointHistoryTargetType;
import com.frozenheart.backend.core.entity.session.Session;
import com.frozenheart.backend.core.entity.session.SessionStatus;
import com.frozenheart.backend.core.entity.session.Subject;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.modules.activityfeed.service.ActivityFeedService;
import com.frozenheart.backend.modules.user.dto.UserPointRewardDto;
import java.time.Instant;
import java.util.List;

/** Shared state and output construction. The caller owns locks, batching and transaction boundaries. */
final class SessionCompletion {
    private SessionCompletion() {}

    static void resolve(Session session, Instant reviewedAt) {
        session.setStatus(SessionStatus.RESOLVED);
        session.setReviewedAt(reviewedAt);
    }

    static UserPointRewardDto reward(Session session, int approvedCount, PointHistoryReason reason) {
        return UserPointRewardDto.builder()
                .userId(session.getProposer().getId())
                .pointsDelta(approvedCount * Point.APPROVED_QUESTION.getPoints())
                .approvedDelta(approvedCount)
                .reason(reason)
                .targetType(PointHistoryTargetType.SESSION)
                .targetId(session.getId())
                .subject(session.getCourseClass().getSubject())
                .build();
    }

    static void createPostAndAddFeed(List<Post> postsToSave, Session s, User proposer, Subject subject,
            String subjectName, String subjectCode, String proposerName, Instant now,
            ActivityFeedService activityFeedService) {
        Post autoPost = new Post();
        autoPost.setPostType(PostType.QUESTION_APPROVED_NOTIFICATION);
        autoPost.setPoster(null); // System post
        autoPost.setSession(s);
        autoPost.setSubject(subject);
        autoPost.setVisibility(PostVisibility.PUBLIC);
        autoPost.setContent("Chúc mừng! Phiên đề xuất câu hỏi môn [" + subjectName + "] có mã học phần ["
                + subjectCode + "] của sinh viên [" + proposerName
                + "] đã có câu hỏi được chấp nhận vào Ngân hàng câu hỏi.");
        autoPost.setUpdatedAt(now);
        autoPost.setCreatedAt(now);

        postsToSave.add(autoPost);

        ActivityFeedMetaData feedMeta = ActivityFeedMetaData.builder()
                .title("Phiên đề xuất câu hỏi môn [" + subjectName + "] đã có câu hỏi được chấp nhận!")
                .subjectCode(subjectCode)
                .subjectName(subjectName)
                .build();
        activityFeedService.logActivity(proposer, ActionType.SESSION_RESOLVED_APPROVED,
                ActivityFeedTargetType.SESSION, s.getId(), feedMeta);
    }
}
