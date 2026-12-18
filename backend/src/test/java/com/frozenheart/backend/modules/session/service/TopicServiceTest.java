package com.frozenheart.backend.modules.session.service;

import com.frozenheart.backend.core.security.CurrentActor;
import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.entity.session.Subject;
import com.frozenheart.backend.core.entity.session.Topic;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.persistence.session.SubjectRepository;
import com.frozenheart.backend.persistence.session.TopicRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TopicServiceTest {
    @Mock TopicRepository topics;
    @Mock SubjectRepository subjects;
    @InjectMocks TopicService service;

    @Test
    void renameAndArchiveKeepsIdAndFiltersStudentDropdown() {
        var subject = Subject.builder().id(7L).build();
        var existing = Topic.builder().id(11L).version(0L).subject(subject).code("TC01").name("Chương 1").build();
        var lecturer = JwtPayload.builder().role("LECTURER").userId(9L).build();
        try (var jwt = mockStatic(CurrentActor.class)) {
            jwt.when(CurrentActor::getCurrentUserPayload).thenReturn(lecturer);
            when(topics.countTeachingAssignments(7L, 9L)).thenReturn(1L);
            when(subjects.lockTopicCatalog(7L)).thenReturn(Optional.of(subject));
            when(topics.findByIdAndSubjectId(11L, 7L)).thenReturn(Optional.of(existing));
            when(topics.findBySubjectIdOrderByNameAsc(7L)).thenReturn(List.of(existing));
            when(topics.saveAndFlush(existing)).thenAnswer(_ -> {
                existing.setVersion(1L);
                return existing;
            });

            var saved = service.save(7L, 11L, "  Lập lịch CPU  ", false, 0L);
            assertEquals(11L, saved.id());
            assertEquals("Lập lịch CPU", saved.name());
            assertFalse(saved.active());
            assertEquals(1L, saved.version());
            assertTrue(service.listActive(7L).isEmpty());
            assertEquals(List.of(saved), service.listManaged(7L));
            assertSame(existing, service.select(7L, 11L, existing));
            assertThrows(AppException.class, () -> service.select(7L, 11L, null));
        }
    }

    @Test
    void rejectsStaleVersionBeforeReapplyingAnOldName() {
        var subject = Subject.builder().id(7L).build();
        var current = Topic.builder().id(11L).version(2L).subject(subject).name("Lập lịch CPU").build();
        var lecturer = JwtPayload.builder().role("LECTURER").userId(10L).build();
        try (var jwt = mockStatic(CurrentActor.class)) {
            jwt.when(CurrentActor::getCurrentUserPayload).thenReturn(lecturer);
            when(topics.countTeachingAssignments(7L, 10L)).thenReturn(1L);
            when(subjects.lockTopicCatalog(7L)).thenReturn(Optional.of(subject));
            when(topics.findByIdAndSubjectId(11L, 7L)).thenReturn(Optional.of(current));

            var failure = assertThrows(AppException.class,
                    () -> service.save(7L, 11L, "Chương 1", false, 1L));

            assertEquals(ResponseCode.STALE_DATA_DETECTED, failure.getResponseCode());
            assertEquals("Lập lịch CPU", current.getName());
            assertTrue(current.isActive());
            verify(topics, never()).saveAndFlush(any());
        }
    }

    @Test
    void deniesManagementOutsideLecturerAssignments() {
        var lecturer = JwtPayload.builder().role("LECTURER").userId(9L).build();
        try (var jwt = mockStatic(CurrentActor.class)) {
            jwt.when(CurrentActor::getCurrentUserPayload).thenReturn(lecturer);
            assertThrows(AppException.class, () -> service.listManaged(7L));
            verify(topics, never()).findBySubjectIdOrderByNameAsc(7L);
        }
    }

    @Test
    void rejectsTopicOutsideTheSubject() {
        when(topics.findBySubjectIdAndIdIn(7L, Set.of(11L))).thenReturn(List.of());
        assertThrows(AppException.class, () -> service.lookup(7L, Set.of(11L)));
    }
}
