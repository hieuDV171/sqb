package com.frozenheart.backend.modules.media.service;

import com.frozenheart.backend.core.entity.conversation.Message;
import com.frozenheart.backend.core.entity.media.MediaItem;
import com.frozenheart.backend.infrastructure.storage.MediaKeys;
import com.frozenheart.backend.modules.media.job.StorageReconciliationCronJob;
import com.frozenheart.backend.persistence.conversation.MessageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StorageReconciliationServiceTest {
    @Mock MessageRepository messages;
    @Mock MediaService media;
    @Mock RedisTemplate<String, String> redis;
    @Mock ZSetOperations<String, String> pending;
    @InjectMocks StorageReconciliationService storage;

    @Test
    void clearsReferencesBeforeDeletingFilesAndKeepsTheThirtyDayCutoff() {
        var message = Message.builder().mediaUrls(List.of(MediaItem.of("key"),
                new MediaItem(null, "legacy", null, null, null, null, null, null, null))).build();
        var page = PageRequest.of(0, 100);
        var earliest = Instant.now().minus(30, ChronoUnit.DAYS);
        when(messages.findRevokedMessagesWithMediaOlderThan(any(), eq(page)))
                .thenReturn(List.of(message)).thenReturn(List.of());
        storage.cleanRevokedMessagesMedia();
        var latest = Instant.now().minus(30, ChronoUnit.DAYS);
        verify(messages, atLeastOnce()).findRevokedMessagesWithMediaOlderThan(
                argThat(t -> !t.isBefore(earliest) && !t.isAfter(latest)), eq(page));
        assertNull(message.getMediaUrls());
        var order = inOrder(messages, media);
        order.verify(messages).saveAll(List.of(message));
        order.verify(media).deleteMedia(List.of("key", "legacy"));
    }

    @Test
    void pendingFilesStayQueuedWhenDeletionFails() {
        when(redis.opsForZSet()).thenReturn(pending);
        when(pending.rangeByScore(eq(MediaKeys.REDIS_PENDING_MEDIA_KEY), eq(0.0), anyDouble(), eq(0L), eq(100L)))
                .thenReturn(Set.of("expired"));
        doThrow(new IllegalStateException("storage unavailable")).when(media).deleteMedia(List.of("expired"));
        var job = new StorageReconciliationCronJob(storage);
        assertThrows(IllegalStateException.class, job::cleanStalePendingMedia);
        verify(pending, never()).remove(anyString(), any(Object[].class));
    }

    @Test
    void weeklyMaintenanceRunsInTheOriginalOrder() {
        var service = spy(storage);
        doNothing().when(service).cleanRevokedMessagesMedia();
        doNothing().when(service).cleanStaleExportFiles();
        doNothing().when(service).cleanStalePendingMedia();
        new StorageReconciliationCronJob(service).runWeeklyStorageReconciliation();
        var order = inOrder(service);
        order.verify(service).cleanRevokedMessagesMedia();
        order.verify(service).cleanStaleExportFiles();
        order.verify(service).cleanStalePendingMedia();
    }
}
