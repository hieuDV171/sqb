package com.frozenheart.backend.modules.notification.service.impl;

import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.entity.notification.*;
import com.frozenheart.backend.core.entity.user.User;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.modules.notification.repository.NotificationInbox;
import com.frozenheart.backend.modules.notification.repository.NotificationRepository;
import com.frozenheart.backend.modules.session.repository.QuestionRepository;
import com.frozenheart.backend.modules.user.repository.UserProfileRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationDetailTest {
    @Mock NotificationRepository repository;
    @Mock NotificationInbox inbox;
    @Mock QuestionRepository questions;
    @Mock UserProfileRepository profiles;
    @InjectMocks NotificationServiceImpl service;

    @BeforeEach
    void login() {
        var auth = new UsernamePasswordAuthenticationToken("test", null);
        auth.setDetails(JwtPayload.builder().userId(7L).role("STUDENT").build());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void hidesLegacyReporterAndResolvesPracticeTargetsInOneBatch() {
        var legacy = Notification.builder().id(5L).type(NotificationType.QUESTION_ERROR_PENALTY)
                .actor(User.builder().id(20L).build()).iconUrl("reporter.png")
                .metadata(NotificationMetadata.builder().source(20L).build())
                .targetId(8L).targetUrl("/questions/8").build();
        var missing = Notification.builder().id(4L).type(NotificationType.QUESTION_ERROR_PENALTY)
                .targetId(9L).targetUrl("/questions/9").build();
        when(inbox.page(7L, Long.MAX_VALUE, 21)).thenReturn(List.of(
                new NotificationInbox.Item(5L, null, 1, 1), new NotificationInbox.Item(4L, null, 1, 1)));
        when(repository.findPage(7L, List.of(5L, 4L))).thenReturn(List.of(legacy, missing));
        var target = mock(QuestionRepository.SearchPracticeTarget.class);
        when(target.getQuestionId()).thenReturn(8L);
        when(target.getSessionId()).thenReturn(3L);
        when(questions.findSearchPracticeTargets(anyList())).thenReturn(List.of(target));
        var list = service.getMyNotifications(null, 20).getItems();
        assertNull(list.getFirst().getActor());
        assertNull(list.getFirst().getIconUrl());
        assertNull(list.getFirst().getMetadata());
        assertEquals("/sessions/3/practice?questionId=8", list.getFirst().getTarget().getUrl());
        assertEquals("/notifications?detail=4", list.getLast().getTarget().getUrl());
        verifyNoInteractions(profiles);
        verify(questions).findSearchPracticeTargets(argThat(ids -> ids.size() == 2 && ids.containsAll(List.of(8L, 9L))));
        when(repository.findByIdAndReceiver_Id(5L, 7L)).thenReturn(Optional.of(legacy));
        var detail = service.getDetail(5L);
        assertNull(detail.getActor());
        assertNull(detail.getMetadata());
    }

    @Test
    void detailIsReceiverScopedAndOnlyRevealsRecapMetadata() {
        var metadata = NotificationMetadata.builder().confirmedQuestions(List.of(
                NotificationMetadata.ConfirmedQuestionDto.builder().questionId(8L).points(0.5).build())).build();
        var recap = Notification.builder().id(6L).type(NotificationType.GAME5_SEMESTER_RECAP).metadata(metadata).build();
        when(repository.findByIdAndReceiver_Id(6L, 7L)).thenReturn(Optional.of(recap));
        assertEquals(8L, service.getDetail(6L).getMetadata().getConfirmedQuestions().getFirst().getQuestionId());
        assertThrows(AppException.class, () -> service.getDetail(7L));
        verify(repository).findByIdAndReceiver_Id(7L, 7L);
        recap.setType(NotificationType.REPORT_REVIEWED);
        assertNull(service.getDetail(6L).getMetadata());
        recap.setType(NotificationType.COMMENT_REPLY);
        assertThrows(AppException.class, () -> service.getDetail(6L));
    }
}
