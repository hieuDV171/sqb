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
    @InjectMocks GamificationServiceImpl games;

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
        var session = Session.builder().id(4L).proposer(User.builder().id(11L).build()).build();
        var q = Question.builder().id(8L).status(QuestionStatus.APPROVED).session(session).build();
        when(reports.findByIdWithReviewContext(any())).thenReturn(
                Optional.of(QuestionErrorReport.builder().question(q).build()));
        when(ledger.lockAndRead(8L, 22L)).thenReturn(new Game5ReviewLedger.State(false, false),
                new Game5ReviewLedger.State(false, false), new Game5ReviewLedger.State(true, true));
        when(ledger.lockAndRead(8L, 23L)).thenReturn(new Game5ReviewLedger.State(false, true));

        games.reviewErrorGame5(22L, 8L, new ReviewErrorRequest(false, null));
        verifyNoInteractions(metrics, writer);
        var confirm = new ReviewErrorRequest(true, null);
        games.reviewErrorGame5(22L, 8L, confirm);
        games.reviewErrorGame5(22L, 8L, confirm);
        games.reviewErrorGame5(23L, 8L, confirm);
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
    void studentCannotReviewOrProbeReport() {
        login("STUDENT");
        assertThrows(AppException.class, () -> games.reviewErrorGame5(22L, 8L, new ReviewErrorRequest(true, null)));
        verifyNoInteractions(ledger, reports, metrics, writer);
    }
}
