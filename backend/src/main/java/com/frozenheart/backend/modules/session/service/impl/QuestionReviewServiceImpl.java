package com.frozenheart.backend.modules.session.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.frozenheart.backend.core.entity.badge.BadgeTriggerEvent;
import com.frozenheart.backend.core.entity.prediction.PointHistoryReason;
import com.frozenheart.backend.core.entity.prediction.PointHistoryTargetType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.frozenheart.backend.core.constant.Point;
import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.modules.session.service.TopicService;
import com.frozenheart.backend.modules.session.service.QuestionQualityCheck;
import com.frozenheart.backend.modules.session.service.DuplicateCheckRequested;
import com.frozenheart.backend.core.dto.pagination.IdCursorPage;
import com.frozenheart.backend.core.entity.media.MediaTarget;
import com.frozenheart.backend.core.entity.media.QuestionMedia;
import com.frozenheart.backend.core.entity.session.DuplicateWarning;
import com.frozenheart.backend.core.entity.session.Question;
import com.frozenheart.backend.core.entity.session.QuestionDifficulty;
import com.frozenheart.backend.core.entity.session.QuestionOption;
import com.frozenheart.backend.core.entity.session.QuestionRejectionCode;
import com.frozenheart.backend.core.entity.session.QuestionStatus;
import com.frozenheart.backend.core.entity.session.Session;
import com.frozenheart.backend.core.entity.session.SessionStatus;
import com.frozenheart.backend.core.entity.session.Subject;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.core.entity.user.UserProfile;
import com.frozenheart.backend.core.entity.user.UserRole;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.core.util.AnonymizerUtil;
import com.frozenheart.backend.modules.session.dto.ApproveQuestionsRequest;
import com.frozenheart.backend.modules.session.dto.ApproveQuestionsResponse;
import com.frozenheart.backend.modules.session.dto.DuplicateMatchResponse;
import com.frozenheart.backend.modules.session.dto.EditQuestionRequest;
import com.frozenheart.backend.modules.session.dto.EditQuestionResponse;
import com.frozenheart.backend.modules.session.dto.ReviewableSessionsResponse;
import com.frozenheart.backend.modules.session.dto.RejectQuestionsRequest;
import com.frozenheart.backend.modules.session.dto.SessionDetailReviewResponse;
import com.frozenheart.backend.modules.session.repository.QuestionRepository;
import com.frozenheart.backend.modules.session.repository.SessionRepository;
import com.frozenheart.backend.modules.session.service.QuestionReviewService;
import com.frozenheart.backend.modules.user.repository.UserProfileRepository;
import com.frozenheart.backend.modules.user.repository.UserRepository;
import com.frozenheart.backend.modules.user.dto.UserPointRewardDto;
import com.frozenheart.backend.modules.user.service.CounterMetricsService;
import lombok.RequiredArgsConstructor;

import com.frozenheart.backend.core.entity.questioneditlog.EditActorType;
import com.frozenheart.backend.core.entity.questioneditlog.QuestionEditLog;
import com.frozenheart.backend.modules.session.repository.QuestionEditLogRepository;

import com.frozenheart.backend.modules.gamification.service.GamificationService;

import com.frozenheart.backend.core.util.MetricService;

import com.frozenheart.backend.core.entity.activityfeed.ActionType;
import com.frozenheart.backend.core.entity.activityfeed.ActivityFeedMetaData;
import com.frozenheart.backend.core.entity.activityfeed.ActivityFeedTargetType;
import com.frozenheart.backend.modules.activityfeed.service.ActivityFeedService;
import com.frozenheart.backend.core.entity.post.Post;
import com.frozenheart.backend.core.entity.post.PostType;
import com.frozenheart.backend.core.entity.post.PostVisibility;
import com.frozenheart.backend.modules.post.repository.PostRepository;
import com.frozenheart.backend.core.dto.event.EntitySearchSyncEvent;
import com.frozenheart.backend.core.dto.event.EntitySearchSyncEvent.EntityType;
import com.frozenheart.backend.modules.badge.service.BadgeService;
import com.frozenheart.backend.core.entity.notification.Notification;
import com.frozenheart.backend.core.entity.notification.NotificationCategory;
import com.frozenheart.backend.core.entity.notification.NotificationTargetType;
import com.frozenheart.backend.core.entity.notification.NotificationType;
import com.frozenheart.backend.core.entity.user.PushNotificationType;
import com.frozenheart.backend.modules.notification.service.NotificationWriter;
import com.frozenheart.backend.modules.notification.service.NotificationWriter.PushMessage;
import org.springframework.context.ApplicationEventPublisher;

@Service
@RequiredArgsConstructor
public class QuestionReviewServiceImpl implements QuestionReviewService {

    private final SessionRepository sessionRepository;
    private final TopicService topicService;
    private final QuestionRepository questionRepository;
    private final QuestionEditLogRepository questionEditLogRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final CounterMetricsService counterMetricsService;
    private final ActivityFeedService activityFeedService;
    private final AnonymizerUtil anonymizerUtil;
    private final GamificationService gamificationService;
    private final PostRepository postRepository;
    private final NotificationWriter notificationWriter;
    private final ApplicationEventPublisher eventPublisher;
    private final BadgeService badgeService;
    private final MetricService metricService;

    @Override
    @Transactional(readOnly = true)
    public ReviewableSessionsResponse getReviewableSessions(Long after, Long before, Integer limit, Long courseClassId, String sortBy, String keyword) {
        int pageSize = (limit != null && limit > 0) ? Math.min(limit, 50) : 10;
        JwtPayload payload = requireReviewerPayload();
        Long lecturerId = UserRole.ADMIN.name().equalsIgnoreCase(payload.getRole())
                ? null
                : payload.getUserId();

        String search = keyword == null ? "" : keyword.strip();
        var page = IdCursorPage.load(after, before, pageSize, Session::getId,
                (next, previous, request) -> sessionRepository.findReviewableSessionsFetchCourseClassAndProposerWithCursor(
                        lecturerId, courseClassId, next, previous, search, request));
        List<Session> sessions = page.items();

        List<Long> proposerIds = sessions.stream()
                .filter(s -> s.getProposer() != null)
                .map(s -> s.getProposer().getId())
                .distinct()
                .toList();

        Map<Long, UserProfile> profileMap = proposerIds.isEmpty() ? Map.of()
                : userProfileRepository.findAllById(proposerIds).stream()
                        .collect(Collectors.toMap(UserProfile::getUserId, p -> p));

        List<ReviewableSessionsResponse.ReviewableSessionItemDto> items = sessions.stream().map(s -> {
            User proposer = s.getProposer();
            UserProfile profile = proposer != null ? profileMap.get(proposer.getId()) : null;
            var courseClass = s.getCourseClass();
            var subject = courseClass != null ? courseClass.getSubject() : null;
            var semester = courseClass != null ? courseClass.getSemester() : null;
            String anonymizedName = proposer != null ? "Học viên " + anonymizerUtil.encodeUserId(proposer.getId())
                    : "Học viên ẩn danh";

            ReviewableSessionsResponse.AuthorDto authorDto = ReviewableSessionsResponse.AuthorDto.builder()
                    .userId(proposer != null ? proposer.getId() : null)
                    .fullName(anonymizedName)
                    .avatarUrl(profile != null ? profile.getAvatarUrl() : null)
                    .frameUrl(profile != null ? profile.getAvatarFrameUrl() : null)
                    .build();

            return ReviewableSessionsResponse.ReviewableSessionItemDto.builder()
                    .sessionId(s.getId())
                    .topic(subject != null ? subject.getName() : null)
                    .subjectId(subject != null ? subject.getId() : null)
                    .subjectCode(subject != null ? subject.getCode() : null)
                    .courseClassId(courseClass != null ? courseClass.getId() : null)
                    .classCode(courseClass != null ? courseClass.getClassCode() : null)
                    .semesterId(semester != null ? semester.getId() : null)
                    .semesterName(semester != null ? semester.getName() : null)
                    .title(s.getTitle())
                    .content(s.getContent())
                    .author(authorDto)
                    .status(s.getStatus() != null ? s.getStatus().name() : "PENDING")
                    .createdAt(s.getCreatedAt())
                    .build();
        }).toList();

        return ReviewableSessionsResponse.builder()
                .items(items)
                .pagination(page.pagination())
                .build();
    }

    @Override
    @Transactional
    public SessionDetailReviewResponse getSessionDetailForReview(Long sessionId) {

        JwtPayload payload = requireReviewerPayload();

        sessionRepository.lockReviewSessions(List.of(sessionId), false);
        Session session = sessionRepository.findByIdFetchCourseClassAndQuestions(sessionId)
                .orElseThrow(() -> new AppException(ResponseCode.SESSION_NOT_FOUND));

        assertCanReviewSession(payload, session);
        beginReview(List.of(session), payload.getUserId());

        List<Question> questions = session.getQuestions() != null ? session.getQuestions().stream()
                .sorted(Comparator.comparingInt(Question::getDisplayOrder))
                .toList() : List.of();

        List<Long> questionIds = questions.stream().map(Question::getId).toList();
        Map<Long, QuestionEditLog> editLogMap = questionIds.isEmpty() ? Map.of()
                : questionEditLogRepository.findLatestByQuestionIdInFetchActor(questionIds).stream()
                        .collect(Collectors.toMap(
                                log -> log.getQuestion().getId(),
                                log -> log));

        List<Long> actorUserIds = editLogMap.values().stream()
                .filter(l -> l.getActor() != null)
                .map(l -> l.getActor().getId())
                .distinct()
                .toList();

        Map<Long, String> actorNameMap = actorUserIds.isEmpty() ? Map.of()
                : userProfileRepository.findAllById(actorUserIds).stream()
                        .collect(Collectors.toMap(
                                UserProfile::getUserId,
                                UserProfile::getFullName));

        List<SessionDetailReviewResponse.SessionQuestionReviewDto> items = questions.stream().map(q -> {
            List<String> imageUrls = contentImageUrls(q);

            List<String> correctKeys = q.getOptions() != null ? q.getOptions().stream()
                    .filter(o -> Boolean.TRUE.equals(o.getIsCorrect()))
                    .map(QuestionOption::getKey)
                    .toList() : List.of();

            String correctAnswerStr = String.join(", ", correctKeys);

            QuestionEditLog log = editLogMap.get(q.getId());
            SessionDetailReviewResponse.QuestionEditLogDto editLogDto = null;
            if (log != null) {
                String actorName = (log.getActorType() == EditActorType.SYSTEM || log.getActor() == null)
                        ? "Hệ thống AI (Tự động sau 3 ngày)"
                        : actorNameMap.getOrDefault(log.getActor().getId(), "Giảng viên");

                editLogDto = SessionDetailReviewResponse.QuestionEditLogDto.builder()
                        .editLogId(log.getId())
                        .actorType(log.getActorType() != null ? log.getActorType().name() : "SYSTEM")
                        .actorName(actorName)
                        .status(log.getStatus() != null ? log.getStatus().name() : "PROPOSED")
                        .beforeState(log.getBeforeState())
                        .afterState(log.getAfterState())
                        .hallucinationAudit(log.getHallucinationAudit())
                        .createdAt(log.getCreatedAt())
                        .build();
            }

            return SessionDetailReviewResponse.SessionQuestionReviewDto.builder()
                    .questionId(q.getId())
                    .topicId(q.getTopic() == null ? null : q.getTopic().getId())
                    .topicName(q.getTopic() == null ? null : q.getTopic().getName())
                    .duplicateCheckStatus(q.getDuplicateCheckStatus() == null ? null : q.getDuplicateCheckStatus().name())
                    .qualityWarning(QuestionQualityCheck.warning(q))
                    .canRetryDuplicateCheck(q.getStatus() == QuestionStatus.PENDING && q.getDuplicateCheckAttempts() != null)
                    .content(q.getContent())
                    .imageUrls(imageUrls)
                    .options(q.getOptions())
                    .correctAnswer(correctAnswerStr)
                    .explanation(q.getExplanation())
                    .difficulty(Objects.requireNonNullElse(q.getDifficulty(), QuestionDifficulty.UNCLASSIFIED))
                    .status(q.getStatus() != null ? q.getStatus().name() : "PENDING")
                    .rejectionCode(q.getRejectionCode())
                    .rejectionReason(q.getRejectionReason())
                    .editLog(editLogDto)
                    .build();
        }).toList();

        List<DuplicateWarning> allWarnings = questions.stream()
                .filter(q -> q.getDuplicateWarnings() != null)
                .flatMap(q -> q.getDuplicateWarnings().stream())
                .toList();

        return SessionDetailReviewResponse.builder()
                .subjectId(session.getCourseClass().getSubject().getId())
                .qualityWarning(QuestionQualityCheck.sessionWarning(questions))
                .sessionStatus(session.getStatus())
                .items(items)
                .duplicateWarnings(allWarnings)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DuplicateMatchResponse> getDuplicateMatches(Long sessionId, Long questionId) {
        JwtPayload reviewer = requireReviewerPayload();
        var question = questionRepository.findByIdFetchSessionAndCourseClass(questionId)
                .filter(item -> sessionId.equals(item.getSession().getId()))
                .orElseThrow(() -> new AppException(ResponseCode.QUESTION_NOT_FOUND));
        var session = question.getSession();
        assertCanReviewSession(reviewer, session);
        if (question.getDuplicateWarnings() == null || question.getDuplicateWarnings().isEmpty()) return List.of();
        var ids = question.getDuplicateWarnings().stream().map(DuplicateWarning::similarQuestionId)
                .filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return List.of();

        return questionRepository.findReviewableDuplicateMatches(ids, sessionId, session.getCourseClass().getSubject().getId())
                .stream().map(match -> new DuplicateMatchResponse(match.getId(), match.getContent(),
                        contentImageUrls(match), match.getOptions() == null ? List.of() : match.getOptions(),
                        match.getExplanation())).toList();
    }

    private static List<String> contentImageUrls(Question question) {
        return question.getOwnedMedias() == null ? List.of() : question.getOwnedMedias().stream()
                .filter(media -> media.getMediaTarget() == MediaTarget.CONTENT)
                .map(QuestionMedia::getUrl).toList();
    }

    @Override
    @Transactional
    public ApproveQuestionsResponse approveQuestions(ApproveQuestionsRequest request) {
        List<Long> questionIds = normalizeQuestionIds(request != null ? request.questionIds() : null);
        JwtPayload payload = requireReviewerPayload();
        List<Question> questions = loadAuthorizedQuestions(questionIds, payload);
        Instant now = Instant.now();

        for (Question q : questions) {
            q.setStatus(QuestionStatus.APPROVED);
            q.setRejectionCode(null);
            q.setRejectionReason(null);
            q.setUpdatedAt(now);
        }

        questionRepository.saveAll(questions);
        metricService.incrementCounter("sqb.exam.questions.reviewed", questions.size(), "decision", "approved");

        return new ApproveQuestionsResponse(0);
    }

    @Override
    @Transactional
    public void rejectQuestions(RejectQuestionsRequest request) {
        List<Long> questionIds = normalizeQuestionIds(request != null ? request.questionIds() : null);
        JwtPayload payload = requireReviewerPayload();
        List<Question> questions = loadAuthorizedQuestions(questionIds, payload);
        Instant now = Instant.now();
        QuestionRejectionCode rejectionCode = request.rejectionCode() != null
                ? request.rejectionCode()
                : QuestionRejectionCode.UNSPECIFIED;
        if (rejectionCode == QuestionRejectionCode.AUTO_REJECTED_ON_COMPLETION
                || rejectionCode == QuestionRejectionCode.ERROR_REPORT_CONFIRMED) {
            throw new AppException(ResponseCode.INVALID_PARAMETER_VALUE,
                    "Mã từ chối này chỉ dành cho hệ thống");
        }
        String rejectionReason = normalizeReason(request.reason());
        if (rejectionCode == QuestionRejectionCode.OTHER && rejectionReason == null) {
            throw new AppException(ResponseCode.MISSING_REQUIRED_PARAMETER,
                    "Vui lòng nhập lý do cụ thể khi chọn lý do khác");
        }
        for (Question q : questions) {
            q.setStatus(QuestionStatus.REJECTED);
            q.setRejectionCode(rejectionCode);
            q.setRejectionReason(rejectionReason);
            q.setUpdatedAt(now);
        }

        questionRepository.saveAll(questions);
        metricService.incrementCounter("sqb.exam.questions.reviewed", questions.size(), "decision", "rejected");
    }

    @Override
    @Transactional
    public EditQuestionResponse editQuestion(Long questionId, EditQuestionRequest request) {
        JwtPayload payload = requireReviewerPayload();
        Long currentUserId = payload.getUserId();

        Instant now = Instant.now();

        Question question = loadAuthorizedQuestions(List.of(questionId), payload).getFirst();

        if (request.topicId() != null) {
            question.setTopic(topicService.select(question.getSession().getCourseClass().getSubject().getId(),
                    request.topicId(), question.getTopic()));
        } else if (Boolean.TRUE.equals(request.clearTopic())) {
            question.setTopic(null);
        }
        if (request.content() != null) {
            question.setContent(request.content());
        }
        if (request.options() != null) {
            question.setOptions(request.options());
        }
        if (request.explanation() != null) {
            question.setExplanation(request.explanation());
        }
        if (request.difficulty() != null) {
            question.setDifficulty(request.difficulty());
        }

        if (Boolean.TRUE.equals(request.autoApprove())) {
            question.setStatus(QuestionStatus.APPROVED);
        } else {
            question.setStatus(QuestionStatus.PENDING);
        }
        question.setRejectionCode(null);
        question.setRejectionReason(null);

        question.setUpdatedAt(now);
        if (request.content() != null || request.options() != null
                || request.topicId() != null || Boolean.TRUE.equals(request.clearTopic())) {
            question.queueDuplicateCheck(request.content() != null || request.options() != null);
            eventPublisher.publishEvent(new DuplicateCheckRequested(question.getSession().getId()));
        }
        questionRepository.save(question);

        return EditQuestionResponse.builder()
                .questionId(question.getId())
                .status(question.getStatus() != null ? question.getStatus().name() : "EDITING")
                .reviewedBy(currentUserId)
                .reviewedAt(now)
                .build();
    }

    @Override
    @Transactional
    public void retryDuplicateCheck(Long questionId) {
        var question = loadAuthorizedQuestions(List.of(questionId), requireReviewerPayload()).getFirst();
        if (question.getStatus() != QuestionStatus.PENDING
                || question.getDuplicateCheckAttempts() == null) {
            throw new AppException(ResponseCode.INVALID_PARAMETER_VALUE, "Câu hỏi không có lượt dò lỗi để thử lại");
        }
        question.queueDuplicateCheck(false);
        eventPublisher.publishEvent(new DuplicateCheckRequested(question.getSession().getId()));
    }

    @Override
    @Transactional
    public void completeSessionReview(Long sessionId) {
        JwtPayload payload = requireReviewerPayload();
        Long currentUserId = payload.getUserId();

        sessionRepository.lockReviewSessions(List.of(sessionId), false);
        Session s = sessionRepository.findByIdFetchCourseClassProposerAndReviewer(sessionId)
                .orElseThrow(() -> new AppException(ResponseCode.SESSION_NOT_FOUND));
        assertCanReviewSession(payload, s);

        if (s.getStatus() == SessionStatus.RESOLVED) {
            return;
        }

        List<Question> questions = questionRepository.findBySessionId(sessionId);
        if (questions.isEmpty()) {
            throw new AppException(ResponseCode.INVALID_PARAMETER_VALUE, "Phiên chưa có câu hỏi để chốt");
        }

        Instant now = Instant.now();
        List<Question> questionsToUpdate = new ArrayList<>();
        for (Question q : questions) {
            if (q.getStatus() == null || q.getStatus() == QuestionStatus.PENDING) {
                q.setStatus(QuestionStatus.REJECTED);
                q.setRejectionCode(QuestionRejectionCode.AUTO_REJECTED_ON_COMPLETION);
                q.setRejectionReason(null);
                q.setUpdatedAt(now);
                questionsToUpdate.add(q);
            }
        }
        if (!questionsToUpdate.isEmpty()) {
            questionRepository.saveAll(questionsToUpdate);
        }

        s.setReviewer(userRepository.getReferenceById(currentUserId));
        s.setReviewedAt(now);
        finalizeSession(s, questions, now);
    }

    private JwtPayload requireReviewerPayload() {
        JwtPayload payload = JwtPayload.getCurrentUserPayload();
        String role = payload.getRole();
        if (!UserRole.LECTURER.name().equalsIgnoreCase(role)
                && !UserRole.ADMIN.name().equalsIgnoreCase(role)) {
            throw new AppException(ResponseCode.REVIEW_PERMISSION_DENIED,
                    "Chỉ giảng viên hoặc quản trị viên mới được phép kiểm duyệt câu hỏi");
        }
        return payload;
    }

    private List<Long> normalizeQuestionIds(List<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            throw new AppException(ResponseCode.MISSING_REQUIRED_PARAMETER,
                    "Danh sách câu hỏi không được để trống");
        }
        if (questionIds.stream().anyMatch(Objects::isNull)) {
            throw new AppException(ResponseCode.INVALID_PARAMETER_VALUE,
                    "ID câu hỏi không được để trống");
        }
        return questionIds.stream().distinct().toList();
    }

    private List<Question> loadAuthorizedQuestions(List<Long> questionIds, JwtPayload payload) {
        List<Long> sessionIds = questionRepository.findSessionIdsForReview(questionIds);
        if (!sessionIds.isEmpty()) {
            sessionRepository.lockReviewSessions(sessionIds, false);
        }
        List<Question> questions = questionRepository.findByIdInFetchSessionCourseClassAndProposer(questionIds);
        if (questions.size() != questionIds.size()) {
            throw new AppException(ResponseCode.QUESTION_NOT_FOUND,
                    "Một hoặc nhiều câu hỏi không tồn tại");
        }
        questions.forEach(question -> assertCanReviewQuestion(payload, question));
        beginReview(questions.stream().map(Question::getSession).distinct().toList(), payload.getUserId());
        return questions;
    }

    private void assertCanReviewQuestion(JwtPayload payload, Question question) {
        if (question == null || question.getSession() == null) {
            throw new AppException(ResponseCode.REVIEW_PERMISSION_DENIED,
                    "Câu hỏi không thuộc phiên đề xuất có thể kiểm duyệt");
        }
        assertCanReviewSession(payload, question.getSession());
        if (question.getSession().getStatus() == SessionStatus.RESOLVED) {
            throw new AppException(ResponseCode.SESSION_REVIEW_FINALIZED, "Phiên đã chốt kết quả duyệt");
        }
    }

    private void beginReview(List<Session> sessions, Long reviewerId) {
        var pending = sessions.stream().filter(session -> session.getStatus() == SessionStatus.PENDING).toList();
        if (pending.isEmpty()) {
            return;
        }
        User reviewer = userRepository.getReferenceById(reviewerId);
        Instant now = Instant.now();
        for (Session session : pending) {
            session.setStatus(SessionStatus.REVIEWING);
            session.setReviewer(reviewer);
            session.setReviewedAt(now);
        }
    }

    private void assertCanReviewSession(JwtPayload payload, Session session) {
        if (UserRole.ADMIN.name().equalsIgnoreCase(payload.getRole())) {
            return;
        }
        if (session == null || session.getCourseClass() == null
                || session.getCourseClass().getLecturer() == null
                || !Objects.equals(session.getCourseClass().getLecturer().getId(), payload.getUserId())) {
            throw new AppException(ResponseCode.REVIEW_PERMISSION_DENIED,
                    "Bạn chỉ có thể duyệt phiên thuộc lớp học phần được phân công");
        }
    }

    private String normalizeReason(String reason) {
        if (reason == null) {
            return null;
        }
        String normalized = reason.trim();
        if (normalized.length() > 1000) {
            throw new AppException(ResponseCode.INVALID_PARAMETER_VALUE,
                    "Lý do từ chối không được vượt quá 1000 ký tự");
        }
        return normalized.isEmpty() ? null : normalized;
    }

    private void finalizeSession(Session session, List<Question> questions, Instant now) {
        session.setStatus(SessionStatus.RESOLVED);
        sessionRepository.save(session);
        gamificationService.onSessionsFinalized(Map.of(session, questions));

        var questionIds = questions.stream().map(Question::getId).toList();
        eventPublisher.publishEvent(EntitySearchSyncEvent.upsert(EntityType.SESSION, session.getId()));
        eventPublisher.publishEvent(EntitySearchSyncEvent.upsertBatch(EntityType.QUESTION, questionIds));
        badgeService.checkAndGrantBadgesBatch(List.of(session.getReviewer()), BadgeTriggerEvent.REVIEWED_SESSIONS, null);

        int approvedCount = (int) questions.stream().filter(q -> q.getStatus() == QuestionStatus.APPROVED).count();
        User proposer = session.getProposer();
        if (approvedCount == 0 || proposer == null) {
            return;
        }

        Subject subject = session.getCourseClass().getSubject();
        String subjectName = subject != null ? subject.getName() : "Môn học";
        String subjectCode = subject != null ? subject.getCode() : "Mã môn";
        String proposerName = anonymizerUtil.encodeUserId(proposer.getId());

        List<Post> posts = new ArrayList<>();
        createPostAndAddFeed(posts, session, proposer, subject, subjectName, subjectCode, proposerName, now,
                activityFeedService);
        Post savedPost = postRepository.save(posts.getFirst());
        eventPublisher.publishEvent(EntitySearchSyncEvent.upsert(EntityType.POST, savedPost.getId()));

        String title = "Câu hỏi của bạn đã được phê duyệt!";
        Notification notification = Notification.builder()
                .receiver(proposer)
                .actor(session.getReviewer())
                .type(NotificationType.QUESTION_APPROVED)
                .category(NotificationCategory.ACADEMIC)
                .title(title)
                .body("Phiên đề xuất môn [" + subjectName + "] (" + subjectCode + ") đã có câu hỏi được duyệt.")
                .targetType(NotificationTargetType.SESSION)
                .targetId(session.getId())
                .creadtedAt(now)
                .build();
        notificationWriter.createWithPush(new PushMessage(notification, title,
                "Phiên đề xuất môn [" + subjectName + "] đã có câu hỏi được chấp nhận vào Ngân hàng câu hỏi.",
                "/sessions/" + session.getId()), PushNotificationType.ACADEMIC);

        counterMetricsService.awardPointsAndApprovedQuestionsBatch(List.of(UserPointRewardDto.builder()
                .userId(proposer.getId())
                .pointsDelta(approvedCount * Point.APPROVED_QUESTION.getPoints())
                .approvedDelta(approvedCount)
                .reason(PointHistoryReason.SESSION_RESOLVED_BONUS)
                .targetType(PointHistoryTargetType.SESSION)
                .targetId(session.getId())
                .subject(subject)
                .build()), session.getCourseClass().getSemester());
    }

    public static void createPostAndAddFeed(List<Post> postsToSave, Session s, User proposer, Subject subject,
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
