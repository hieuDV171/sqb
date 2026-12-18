package com.frozenheart.backend.modules.session.service.impl;

import com.frozenheart.backend.core.constant.Point;
import com.frozenheart.backend.core.entity.prediction.PointHistoryReason;
import com.frozenheart.backend.core.entity.prediction.PointHistoryTargetType;
import com.frozenheart.backend.modules.user.dto.UserPointRewardDto;
import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.entity.session.DuplicateWarning;
import com.frozenheart.backend.core.entity.session.Question;
import com.frozenheart.backend.core.entity.session.QuestionDifficulty;
import com.frozenheart.backend.core.entity.session.QuestionOption;
import com.frozenheart.backend.core.entity.session.QuestionRejectionCode;
import com.frozenheart.backend.core.entity.session.QuestionStatus;
import com.frozenheart.backend.core.entity.session.Session;
import com.frozenheart.backend.core.entity.session.SessionStatus;
import com.frozenheart.backend.core.entity.session.Subject;
import com.frozenheart.backend.core.entity.session.Semester;
import com.frozenheart.backend.core.entity.post.Post;
import com.frozenheart.backend.core.entity.user.CourseClass;
import com.frozenheart.backend.core.entity.user.PushNotificationType;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.core.entity.user.UserRole;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.core.util.AnonymizerUtil;
import com.frozenheart.backend.core.util.MetricService;
import com.frozenheart.backend.modules.activityfeed.service.ActivityFeedService;
import com.frozenheart.backend.modules.badge.service.BadgeService;
import com.frozenheart.backend.modules.gamification.service.GamificationService;
import com.frozenheart.backend.modules.notification.service.NotificationWriter;
import com.frozenheart.backend.persistence.post.PostRepository;
import com.frozenheart.backend.modules.session.dto.ApproveQuestionsRequest;
import com.frozenheart.backend.modules.session.dto.EditQuestionRequest;
import com.frozenheart.backend.modules.session.dto.RejectQuestionsRequest;
import com.frozenheart.backend.persistence.session.QuestionEditLogRepository;
import com.frozenheart.backend.persistence.session.QuestionRepository;
import com.frozenheart.backend.persistence.session.QuestionErrorReportRepository;
import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport;
import com.frozenheart.backend.core.entity.socialinteraction.UserRatingId;
import com.frozenheart.backend.modules.session.dto.BankConflictRequest;
import com.frozenheart.backend.modules.session.dto.BankConflictRequest.Action;
import org.mockito.ArgumentCaptor;
import com.frozenheart.backend.persistence.session.SessionRepository;
import com.frozenheart.backend.persistence.user.UserProfileRepository;
import com.frozenheart.backend.persistence.user.UserRepository;
import com.frozenheart.backend.modules.user.service.CounterMetricsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuestionReviewServiceImplTest {

    @Mock SessionRepository sessionRepository;
    @Mock QuestionRepository questionRepository;
    @Mock QuestionErrorReportRepository errorReports;
    @Mock QuestionEditLogRepository questionEditLogRepository;
    @Mock UserRepository userRepository;
    @Mock UserProfileRepository userProfileRepository;
    @Mock CounterMetricsService counterMetricsService;
    @Mock ActivityFeedService activityFeedService;
    @Mock AnonymizerUtil anonymizerUtil;
    @Mock GamificationService gamificationService;
    @Mock PostRepository postRepository;
    @Mock NotificationWriter notificationWriter;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock BadgeService badgeService;
    @Mock MetricService metricService;

    @InjectMocks QuestionReviewServiceImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void reviewableQueueIsScopedToAssignedAndSelectedCourseClass() {
        setCurrentUser(7L, UserRole.LECTURER);
        User lecturer = User.builder().id(7L).build();
        Subject subject = Subject.builder().id(11L).code("IT4788").name("Phát triển ứng dụng đa nền tảng").build();
        Semester semester = Semester.builder().id(61L).name("20261").active(true).build();
        CourseClass courseClass = CourseClass.builder()
                .id(20L)
                .classCode("IT4788-01")
                .lecturer(lecturer)
                .subject(subject)
                .semester(semester)
                .build();
        Session session = Session.builder()
                .id(30L)
                .courseClass(courseClass)
                .status(SessionStatus.REVIEWING)
                .title("Phiên cần duyệt")
                .build();
        when(sessionRepository.findReviewableSessionsFetchCourseClassAndProposerWithCursor(
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.eq(20L),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq(""),
                any(Pageable.class)))
                .thenReturn(List.of(session));

        var response = service.getReviewableSessions(null, null, 10, 20L, "createdAt,desc", null);

        assertEquals(1, response.items().size());
        assertEquals("IT4788-01", response.items().getFirst().classCode());
        assertEquals("20261", response.items().getFirst().semesterName());
        verify(sessionRepository).findReviewableSessionsFetchCourseClassAndProposerWithCursor(
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.eq(20L),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq(""),
                any(Pageable.class));
    }

    @Test
    void assignedLecturerCanRejectWithStructuredReason() {
        setCurrentUser(7L, UserRole.LECTURER);
        Question question = questionAssignedTo(101L, 7L);
        question.setStatus(QuestionStatus.APPROVED);
        when(questionRepository.findByIdInFetchSessionCourseClassAndProposer(List.of(101L)))
                .thenReturn(List.of(question));

        service.rejectQuestions(new RejectQuestionsRequest(
                List.of(101L), QuestionRejectionCode.DUPLICATE, "  Trùng câu đã có  "));

        assertEquals(QuestionStatus.REJECTED, question.getStatus());
        assertEquals(QuestionRejectionCode.DUPLICATE, question.getRejectionCode());
        assertEquals("Trùng câu đã có", question.getRejectionReason());
        assertEquals(SessionStatus.REVIEWING, question.getSession().getStatus());
        verify(questionRepository).saveAll(List.of(question));
        verifyNoInteractions(counterMetricsService, gamificationService, eventPublisher);
    }

    @Test
    void originalReviewCannotUseGame5RejectionCode() {
        setCurrentUser(7L, UserRole.LECTURER);
        Question question = questionAssignedTo(101L, 7L);
        when(questionRepository.findByIdInFetchSessionCourseClassAndProposer(List.of(101L)))
                .thenReturn(List.of(question));
        var request = new RejectQuestionsRequest(List.of(101L), QuestionRejectionCode.ERROR_REPORT_CONFIRMED, null);
        assertEquals(ResponseCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class,
                () -> service.rejectQuestions(request)).getResponseCode());
    }

    @Test
    void studentCannotUseReviewEndpoint() {
        setCurrentUser(9L, UserRole.STUDENT);

        AppException exception = assertThrows(AppException.class,
                () -> service.rejectQuestions(new RejectQuestionsRequest(
                        List.of(101L), QuestionRejectionCode.UNSPECIFIED, null)));

        assertEquals(ResponseCode.REVIEW_PERMISSION_DENIED, exception.getResponseCode());
        verifyNoInteractions(questionRepository);
    }

    @Test
    void loadsTheStoredMatchIdsInOneBatchAndReturnsOptionsAndExplanation() {
        setCurrentUser(7L, UserRole.LECTURER);
        var source = questionAssignedTo(101L, 7L);
        source.getSession().getCourseClass().setSubject(Subject.builder().id(12L).build());
        var warning = DuplicateWarning.builder().similarQuestionId(102L).build();
        source.setDuplicateWarnings(List.of(warning, warning));
        var option = new QuestionOption();
        option.setKey("B");
        option.setIsCorrect(true);
        var match = Question.builder().id(102L).content("Câu đối sánh").options(List.of(option))
                .explanation("Lời giải").build();
        when(questionRepository.findByIdFetchSessionAndCourseClass(101L)).thenReturn(Optional.of(source));
        when(questionRepository.findReviewableDuplicateMatches(List.of(102L), 30L, 12L)).thenReturn(List.of(match));

        var result = service.getDuplicateMatches(30L, 101L).getFirst();

        assertEquals(102L, result.questionId());
        assertEquals("Lời giải", result.explanation());
        assertEquals(true, result.options().getFirst().getIsCorrect());
        assertEquals(ResponseCode.QUESTION_NOT_FOUND, assertThrows(AppException.class,
                () -> service.getDuplicateMatches(31L, 101L)).getResponseCode());
        verify(questionRepository).findReviewableDuplicateMatches(List.of(102L), 30L, 12L);
    }

    @Test
    void lecturerCannotReviewAnotherLecturersClass() {
        setCurrentUser(7L, UserRole.LECTURER);
        Question question = questionAssignedTo(101L, 8L);
        when(questionRepository.findByIdInFetchSessionCourseClassAndProposer(List.of(101L)))
                .thenReturn(List.of(question));

        AppException exception = assertThrows(AppException.class,
                () -> service.rejectQuestions(new RejectQuestionsRequest(
                        List.of(101L), QuestionRejectionCode.LOW_QUALITY, null)));

        assertEquals(ResponseCode.REVIEW_PERMISSION_DENIED, exception.getResponseCode());
        verify(userRepository, never()).getReferenceById(7L);
        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void approvingQuestionClearsPreviousRejectionMetadata() {
        setCurrentUser(7L, UserRole.LECTURER);
        Question question = questionAssignedTo(101L, 7L);
        question.setStatus(QuestionStatus.REJECTED);
        question.setDifficulty(QuestionDifficulty.UNCLASSIFIED);
        question.setRejectionCode(QuestionRejectionCode.OTHER);
        question.setRejectionReason("Lý do cũ");
        when(questionRepository.findByIdInFetchSessionCourseClassAndProposer(List.of(101L)))
                .thenReturn(List.of(question));

        var response = service.approveQuestions(new ApproveQuestionsRequest(List.of(101L)));

        assertEquals(QuestionStatus.APPROVED, question.getStatus());
        assertEquals(QuestionDifficulty.UNCLASSIFIED, question.getDifficulty());
        assertNull(question.getRejectionCode());
        assertNull(question.getRejectionReason());
        assertEquals(SessionStatus.REVIEWING, question.getSession().getStatus());
        assertEquals(0.0, response.pointsEarned());
        verifyNoInteractions(counterMetricsService, gamificationService, eventPublisher);
    }

    @Test
    void lecturerCanChangeDifficultyAndApproveInTheSameEdit() {
        setCurrentUser(7L, UserRole.LECTURER);
        Question question = questionAssignedTo(101L, 7L);
        question.setDifficulty(QuestionDifficulty.EASY);
        when(questionRepository.findByIdInFetchSessionCourseClassAndProposer(List.of(101L)))
                .thenReturn(List.of(question));

        service.editQuestion(101L, EditQuestionRequest.builder()
                .difficulty(QuestionDifficulty.HARD)
                .autoApprove(true)
                .build());

        assertEquals(QuestionDifficulty.HARD, question.getDifficulty());
        assertEquals(QuestionStatus.APPROVED, question.getStatus());
        verify(questionRepository).save(question);
    }

    @Test
    void chotWithNoPendingQuestionsFinalizesOnceAndRewardsOnlyOnFirstCall() {
        setCurrentUser(7L, UserRole.LECTURER);
        Question question = questionAssignedTo(101L, 7L);
        question.setStatus(QuestionStatus.APPROVED);
        Session session = question.getSession();
        session.setProposer(User.builder().id(9L).build());
        session.getCourseClass().setSubject(Subject.builder().id(10L).code("IT").name("Môn học").build());
        Semester semester = Semester.builder().id(22L).build();
        session.getCourseClass().setSemester(semester);
        when(sessionRepository.findByIdFetchCourseClassProposerAndReviewer(30L)).thenReturn(Optional.of(session));
        when(questionRepository.findBySessionId(30L)).thenReturn(List.of(question));
        when(userRepository.getReferenceById(7L)).thenReturn(User.builder().id(7L).build());
        when(postRepository.save(any(Post.class))).thenReturn(Post.builder().id(20L).build());

        service.completeSessionReview(30L);
        service.completeSessionReview(30L);

        assertEquals(SessionStatus.RESOLVED, session.getStatus());
        verify(sessionRepository, times(2)).lockReviewSessions(List.of(30L), false);
        verify(sessionRepository).save(session);
        verify(gamificationService).onSessionsFinalized(Map.of(session, List.of(question)));
        var expected = new UserPointRewardDto(9L, Point.APPROVED_QUESTION.getPoints(), 1,
                PointHistoryReason.SESSION_RESOLVED_BONUS, PointHistoryTargetType.SESSION, 30L,
                session.getCourseClass().getSubject());
        verify(counterMetricsService).awardPointsAndApprovedQuestionsBatch(List.of(expected), semester);
        verify(notificationWriter).createWithPush(any(), eq(PushNotificationType.ACADEMIC));
        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void chotRejectsPendingQuestionsWithoutRewardingAnAllRejectedSession() {
        setCurrentUser(7L, UserRole.LECTURER);
        Question question = questionAssignedTo(101L, 7L);
        Session session = question.getSession();
        when(sessionRepository.findByIdFetchCourseClassProposerAndReviewer(30L)).thenReturn(Optional.of(session));
        when(questionRepository.findBySessionId(30L)).thenReturn(List.of(question));
        when(userRepository.getReferenceById(7L)).thenReturn(User.builder().id(7L).build());

        service.completeSessionReview(30L);

        assertEquals(SessionStatus.RESOLVED, session.getStatus());
        assertEquals(QuestionStatus.REJECTED, question.getStatus());
        assertEquals(QuestionRejectionCode.AUTO_REJECTED_ON_COMPLETION, question.getRejectionCode());
        verify(questionRepository).saveAll(List.of(question));
        verifyNoInteractions(counterMetricsService, notificationWriter, postRepository);
    }

    @Test
    void finalizedSessionBlocksAllDecisionEndpointsEvenForAdmin() {
        setCurrentUser(7L, UserRole.ADMIN);
        Question question = questionAssignedTo(101L, 7L);
        question.getSession().setStatus(SessionStatus.RESOLVED);
        when(questionRepository.findSessionIdsForReview(List.of(101L))).thenReturn(List.of(30L));
        when(questionRepository.findByIdInFetchSessionCourseClassAndProposer(List.of(101L)))
                .thenReturn(List.of(question));

        assertEquals(ResponseCode.SESSION_REVIEW_FINALIZED, assertThrows(AppException.class,
                () -> service.approveQuestions(new ApproveQuestionsRequest(List.of(101L)))).getResponseCode());
        assertEquals(ResponseCode.SESSION_REVIEW_FINALIZED, assertThrows(AppException.class,
                () -> service.rejectQuestions(new RejectQuestionsRequest(
                        List.of(101L), QuestionRejectionCode.DUPLICATE, null))).getResponseCode());
        assertEquals(ResponseCode.SESSION_REVIEW_FINALIZED, assertThrows(AppException.class,
                () -> service.editQuestion(101L, EditQuestionRequest.builder().content("Sửa").build())).getResponseCode());
        verify(sessionRepository, times(3)).lockReviewSessions(List.of(30L), false);
        verify(questionRepository, never()).saveAll(anyList());
        verify(questionRepository, never()).save(any(Question.class));
    }

    private Question sourceWithConflict() {
        var source = questionAssignedTo(101L, 7L);
        source.getSession().getCourseClass().setSubject(Subject.builder().id(12L).build());
        source.setContent("FIFO?");
        source.setOptions(options(true));
        source.setDuplicateWarnings(List.of(DuplicateWarning.builder().questionId(101L).similarQuestionId(102L)
                .scope(DuplicateWarning.Scope.QUESTION_BANK).kind(DuplicateWarning.Kind.ANSWER_CONFLICT).build()));
        when(questionRepository.findByIdFetchSessionAndCourseClass(101L)).thenReturn(Optional.of(source));
        return source;
    }

    private List<QuestionOption> options(boolean first) {
        var a = new QuestionOption();
        a.setText("Queue");
        a.setIsCorrect(first);
        var b = new QuestionOption();
        b.setText("Stack");
        b.setIsCorrect(!first);
        return List.of(a, b);
    }

    private Question bankQuestion(long owner) {
        var old = questionAssignedTo(102L, owner);
        old.getSession().setId(31L);
        old.getSession().setStatus(SessionStatus.RESOLVED);
        old.getSession().getCourseClass().setId(21L);
        old.getSession().getCourseClass().setSubject(Subject.builder().id(12L).build());
        old.setStatus(QuestionStatus.APPROVED);
        old.setContent("FIFO?");
        old.setOptions(options(false));
        when(questionRepository.lockBankQuestion(102L)).thenReturn(Optional.of(102L));
        when(questionRepository.findByIdFetchSessionAndCourseClass(102L)).thenReturn(Optional.of(old));
        return old;
    }

    private void resolve(Action action) {
        service.resolveBankConflict(30L, 101L, 102L, new BankConflictRequest(action, "  FIFO dùng hàng đợi  "));
    }

    @Test
    void ownerWithdrawsOnlyOldQuestionWithoutScoringOrReopeningItsSession() {
        setCurrentUser(7L, UserRole.LECTURER);
        var source = sourceWithConflict();
        var old = bankQuestion(7L);
        when(questionRepository.findReviewableDuplicateMatches(List.of(102L), 30L, 12L)).thenReturn(List.of(old));
        assertEquals(Action.WITHDRAW, service.getDuplicateMatches(30L, 101L).getFirst().bankAction());
        resolve(Action.WITHDRAW);
        assertEquals(true, old.hasConfirmedError());
        assertEquals("FIFO dùng hàng đợi", old.getRejectionReason());
        var after = service.getDuplicateMatches(30L, 101L).getFirst();
        assertEquals(true, after.withdrawn());
        assertNull(after.bankAction());
        assertEquals(SessionStatus.RESOLVED, old.getSession().getStatus());
        assertEquals(QuestionStatus.PENDING, source.getStatus());
        assertEquals(SessionStatus.REVIEWING, source.getSession().getStatus());
        assertThrows(AppException.class, () -> resolve(Action.WITHDRAW));
        verifyNoInteractions(counterMetricsService, gamificationService, notificationWriter);
    }

    @Test
    void otherLecturerMustRequestReviewAndCannotSubmitTwice() {
        setCurrentUser(7L, UserRole.LECTURER);
        sourceWithConflict();
        var old = bankQuestion(9L);
        when(questionRepository.findReviewableDuplicateMatches(List.of(102L), 30L, 12L)).thenReturn(List.of(old));
        assertEquals(Action.REQUEST_REVIEW, service.getDuplicateMatches(30L, 101L).getFirst().bankAction());
        assertEquals(ResponseCode.REVIEW_PERMISSION_DENIED,
                assertThrows(AppException.class, () -> resolve(Action.WITHDRAW)).getResponseCode());
        resolve(Action.REQUEST_REVIEW);
        var captured = ArgumentCaptor.forClass(QuestionErrorReport.class);
        verify(errorReports).save(captured.capture());
        var item = captured.getValue();
        assertEquals(QuestionErrorReport.Status.PENDING, item.getStatus());
        assertEquals(QuestionErrorReport.ReportSource.ANSWER_CONFLICT, item.getReportSource());
        assertEquals(new UserRatingId(7L, 102L), item.getId());
        assertEquals("FIFO dùng hàng đợi", item.getDescription());
        var sent = ArgumentCaptor.forClass(NotificationWriter.PushMessage.class);
        verify(notificationWriter).createWithPush(sent.capture(), any());
        assertEquals(9L, sent.getValue().notification().getReceiver().getId());
        when(errorReports.existsById(item.getId())).thenReturn(true);
        when(errorReports.findOwnReports(7L, List.of(102L))).thenReturn(List.of(item));
        assertThrows(AppException.class, () -> resolve(Action.REQUEST_REVIEW));
        var refreshed = service.getDuplicateMatches(30L, 101L).getFirst();
        assertEquals(true, refreshed.reviewRequested());
        assertNull(refreshed.bankAction());
        assertEquals(QuestionStatus.APPROVED, old.getStatus());
        verifyNoInteractions(counterMetricsService, gamificationService);
    }

    @Test
    void adminCanWithdrawButCannotActOnStaleOrUnrelatedMatch() {
        setCurrentUser(8L, UserRole.ADMIN);
        var source = sourceWithConflict();
        var old = bankQuestion(9L);
        old.setOptions(options(true));
        assertThrows(AppException.class, () -> resolve(Action.WITHDRAW));
        old.setOptions(options(false));
        old.getSession().getCourseClass().setSubject(Subject.builder().id(13L).build());
        assertThrows(AppException.class, () -> resolve(Action.WITHDRAW));
        old.getSession().getCourseClass().setSubject(source.getSession().getCourseClass().getSubject());
        resolve(Action.WITHDRAW);
        assertEquals(true, old.hasConfirmedError());
    }

    @Test
    void noConflictActionWithoutVerifiedSourceAndReason() {
        setCurrentUser(8L, UserRole.STUDENT);
        assertThrows(AppException.class, () -> resolve(Action.WITHDRAW));
        setCurrentUser(8L, UserRole.LECTURER);
        var source = sourceWithConflict();
        assertThrows(AppException.class, () -> resolve(Action.WITHDRAW));
        setCurrentUser(7L, UserRole.LECTURER);
        assertThrows(AppException.class, () -> service.resolveBankConflict(30L, 101L, 102L,
                new BankConflictRequest(Action.WITHDRAW, "  ")));
        assertThrows(AppException.class, () -> service.resolveBankConflict(30L, 101L, 103L,
                new BankConflictRequest(Action.WITHDRAW, "Sai")));
        source.getSession().setStatus(SessionStatus.RESOLVED);
        assertThrows(AppException.class, () -> resolve(Action.WITHDRAW));
        source.getSession().setStatus(SessionStatus.REVIEWING);
        source.setDuplicateWarnings(List.of(DuplicateWarning.builder().similarQuestionId(102L)
                .scope(DuplicateWarning.Scope.SAME_SESSION).kind(DuplicateWarning.Kind.ANSWER_CONFLICT).build()));
        assertThrows(AppException.class, () -> resolve(Action.WITHDRAW));
        verify(questionRepository, never()).lockBankQuestion(any());
        verifyNoInteractions(errorReports, counterMetricsService, gamificationService, notificationWriter);
    }

    private Question questionAssignedTo(Long questionId, Long lecturerId) {
        User lecturer = User.builder().id(lecturerId).build();
        CourseClass courseClass = CourseClass.builder().id(20L).lecturer(lecturer).build();
        Session session = Session.builder().id(30L).courseClass(courseClass).status(SessionStatus.REVIEWING).build();
        return Question.builder()
                .id(questionId)
                .session(session)
                .status(QuestionStatus.PENDING)
                .displayOrder(1)
                .build();
    }

    private void setCurrentUser(Long userId, UserRole role) {
        JwtPayload payload = JwtPayload.builder()
                .userId(userId)
                .role(role.name())
                .build();
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken("test", null, List.of());
        authentication.setDetails(payload);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
