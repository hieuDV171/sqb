package com.frozenheart.backend.modules.gamification.service.impl;

import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.entity.notification.NotificationType;
import com.frozenheart.backend.core.entity.session.*;
import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport;
import com.frozenheart.backend.core.entity.user.PushNotificationType;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.modules.gamification.dto.ReviewErrorRequest;
import com.frozenheart.backend.modules.gamification.repository.Game5ReviewLedger;
import com.frozenheart.backend.modules.notification.service.NotificationWriter;
import com.frozenheart.backend.modules.session.repository.QuestionErrorReportRepository;
import com.frozenheart.backend.modules.session.service.CurrentSemesterService;
import com.frozenheart.backend.modules.user.service.CounterMetricsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.frozenheart.backend.modules.gamification.service.Game5ReviewService;
import com.frozenheart.backend.modules.gamification.service.Game5ReportKey;
import com.frozenheart.backend.modules.gamification.repository.Game5Queue;
import com.frozenheart.backend.modules.session.repository.QuestionRepository;
import com.frozenheart.backend.core.entity.user.CourseClass;
import com.frozenheart.backend.core.entity.socialinteraction.UserRatingId;
import com.frozenheart.backend.core.entity.socialinteraction.QuestionErrorReport.Status;
import java.util.List;
import java.util.Set;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Game5ReviewTest {
    @Mock Game5ReviewLedger ledger;
    @Mock QuestionErrorReportRepository reports;
    @Mock CounterMetricsService metrics;
    @Mock CurrentSemesterService semesters;
    @Mock NotificationWriter writer;
    @Mock Game5Queue queue;
    @Mock QuestionRepository questions;
    @Spy Game5ReportKey keys = new Game5ReportKey("test-salt");
    @InjectMocks Game5ReviewService games;

    private final Question q = Question.builder().id(8L).status(QuestionStatus.APPROVED)
            .session(Session.builder().id(4L).proposer(User.builder().id(11L).build())
                    .courseClass(CourseClass.builder().subject(Subject.builder().name("SQL").build()).build())
                    .status(SessionStatus.RESOLVED).build()).build();

    private QuestionErrorReport report(long id) {
        return QuestionErrorReport.builder().id(new UserRatingId(id, 8L)).question(q)
                .status(Status.PENDING).description("Sai đáp án").build();
    }

    private ReviewErrorRequest approve(QuestionErrorReport item) {
        return new ReviewErrorRequest(keys.of(item), true, null);
    }

    private void login(String role) {
        var auth = new UsernamePasswordAuthenticationToken("test", null);
        auth.setDetails(JwtPayload.builder().userId(7L).role(role).build());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void retriesAndDistinctReportersProduceOneAnonymousPenalty() {
        login("LECTURER");
        var first = report(22);
        var second = report(23);
        when(questions.findForErrorReview(8L, 7L)).thenReturn(Optional.of(q));
        when(reports.findAllForQuestion(8L)).thenReturn(List.of(first, second));
        when(ledger.lockAndRead(8L)).thenReturn(new Game5ReviewLedger.State(Set.of(), false),
                new Game5ReviewLedger.State(Set.of(22L), true));

        games.review(8L, approve(first));
        assertEquals(QuestionStatus.REJECTED, q.getStatus());
        assertTrue(q.hasConfirmedError());
        assertEquals(SessionStatus.RESOLVED, q.getSession().getStatus());
        games.review(8L, approve(first));
        games.review(8L, approve(second));
        assertEquals(Status.CONFIRMED, second.getStatus());
        verify(metrics).awardSecretPoints(eq(22L), anyDouble(), any(), any(), eq(8L), any(), any());
        verify(metrics).awardSecretPoints(eq(23L), anyDouble(), any(), any(), eq(8L), any(), any());
        verify(metrics).deductPublicPoints(eq(11L), anyDouble(), any(), any(), eq(8L), any(), any());
        verifyNoMoreInteractions(metrics);
        var sent = ArgumentCaptor.forClass(NotificationWriter.PushMessage.class);
        verify(writer).createWithPush(sent.capture(), eq(PushNotificationType.ACADEMIC));
        var penalty = sent.getValue().notification();
        assertEquals(NotificationType.QUESTION_ERROR_PENALTY, penalty.getType());
        assertEquals(11L, penalty.getReceiver().getId());
        assertNull(penalty.getActor());
        assertNull(penalty.getMetadata());
        assertEquals("/sessions/4/practice?questionId=8", sent.getValue().targetUrl());
    }

    @Test
    void staffConfirmationWithdrawsWithoutAnyGamePointsEvenOnRetry() {
        login("LECTURER");
        var staff = report(23);
        staff.setReportSource(QuestionErrorReport.ReportSource.ANSWER_CONFLICT);
        when(questions.findForErrorReview(8L, 7L)).thenReturn(Optional.of(q));
        when(reports.findAllForQuestion(8L)).thenReturn(List.of(staff));
        when(ledger.lockAndRead(8L)).thenReturn(new Game5ReviewLedger.State(Set.of(), false));
        games.review(8L, approve(staff));
        games.review(8L, approve(staff));
        assertEquals(Status.CONFIRMED, staff.getStatus());
        assertEquals(QuestionErrorReport.ReportSource.ANSWER_CONFLICT, staff.getReportSource());
        assertTrue(q.hasConfirmedError());
        assertEquals(SessionStatus.RESOLVED, q.getSession().getStatus());
        verifyNoInteractions(metrics, semesters, writer);
    }

    @Test
    void staffRejectionKeepsQuestionAndPoints() {
        login("ADMIN");
        var staff = report(23);
        staff.setReportSource(QuestionErrorReport.ReportSource.ANSWER_CONFLICT);
        when(questions.findForErrorReview(8L, null)).thenReturn(Optional.of(q));
        when(reports.findAllForQuestion(8L)).thenReturn(List.of(staff));
        when(ledger.lockAndRead(8L)).thenReturn(new Game5ReviewLedger.State(Set.of(), false));
        games.review(8L, new ReviewErrorRequest(keys.of(staff), false, "Đáp án đúng"));
        assertEquals(Status.REJECTED, staff.getStatus());
        assertEquals(QuestionErrorReport.ReportSource.ANSWER_CONFLICT, staff.getReportSource());
        assertEquals(QuestionStatus.APPROVED, q.getStatus());
        verifyNoInteractions(metrics, semesters, writer);
    }

    @Test
    void studentCannotReviewOrProbeReport() {
        login("STUDENT");
        assertThrows(AppException.class, () -> games.review(8L, approve(report(22))));
        assertThrows(AppException.class, () -> games.detail(8L));
        assertThrows(AppException.class, games::counts);
        assertThrows(AppException.class, () -> games.groups(Status.PENDING, null, "", 0));
        verifyNoInteractions(ledger, reports, metrics, writer, queue, questions);
    }

    @Test
    void assignedScopeRequiredForReadAndWrite() {
        login("LECTURER");
        assertThrows(AppException.class, () -> games.detail(8L));
        assertThrows(AppException.class, () -> games.review(8L, approve(report(22))));
        verify(questions, times(2)).findForErrorReview(8L, 7L);
        verifyNoInteractions(reports, metrics, writer);
    }

    @Test
    void rejectionIsFinalAndDoesNotChangeQuestion() {
        login("ADMIN");
        var item = report(22);
        when(questions.findForErrorReview(8L, null)).thenReturn(Optional.of(q));
        when(reports.findAllForQuestion(8L)).thenReturn(List.of(item));
        games.review(8L, new ReviewErrorRequest(keys.of(item), false, "  Đáp án đúng  "));
        assertEquals(Status.REJECTED, item.getStatus());
        assertEquals(7L, item.getReviewedBy());
        assertNotNull(item.getReviewedAt());
        assertEquals("Đáp án đúng", item.getReviewNote());
        assertThrows(AppException.class, () -> games.review(8L, approve(item)));
        assertEquals(QuestionStatus.APPROVED, q.getStatus());
        verifyNoInteractions(metrics, writer);
    }

    @Test
    void editsInvalidateOpenReviewAndLegacyRewardsAreClosed() {
        login("LECTURER");
        var item = report(22);
        var old = report(26);
        old.setStatus(null);
        when(questions.findForErrorReview(8L, 7L)).thenReturn(Optional.of(q));
        when(reports.findAllForQuestion(8L)).thenReturn(List.of(item, old));
        var state = new Game5ReviewLedger.State(Set.of(26L), true);
        when(ledger.read(8)).thenReturn(state);
        when(ledger.lockAndRead(8)).thenReturn(state);
        var detail = games.detail(8L);
        assertEquals(Status.CONFIRMED, detail.reports().getLast().status());
        assertNotEquals(detail.reports().getFirst().reportKey(), detail.reports().getLast().reportKey());
        var stale = approve(item);
        item.setDescription("Cập nhật");
        assertThrows(AppException.class, () -> games.review(8L, stale));
        games.review(8L, approve(old));
        verifyNoInteractions(metrics, writer);
    }
}
