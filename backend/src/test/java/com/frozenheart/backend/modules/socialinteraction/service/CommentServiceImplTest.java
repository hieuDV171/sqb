package com.frozenheart.backend.modules.socialinteraction.service;

import com.frozenheart.backend.core.entity.socialinteraction.Comment;
import com.frozenheart.backend.core.entity.socialinteraction.InteractionTargetType;
import com.frozenheart.backend.modules.socialinteraction.dto.CommentResponseDto;
import com.frozenheart.backend.modules.socialinteraction.repository.CommentRepository;
import com.frozenheart.backend.modules.socialinteraction.service.helper.InteractionTargetValidator;
import com.frozenheart.backend.modules.socialinteraction.service.impl.CommentServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceImplTest {
    private static final long POST_ID = 1218;

    @Mock CommentRepository repository;
    @Mock InteractionTargetValidator targetValidator;
    @InjectMocks CommentServiceImpl service;

    @Test
    void returnsBranchMetadataForDirectPreviewsInOneBatch() {
        var root = comment(1L, null);
        var otherRoot = comment(2L, null);
        var firstReply = comment(3L, root);
        var secondReply = comment(4L, root);
        when(repository.findByTargetTypeAndTargetIdAndParentCommentIsNullAndIdLessThanOrderByIdDesc(
                "POST", POST_ID, Long.MAX_VALUE, PageRequest.of(0, 16))).thenReturn(List.of(otherRoot, root));
        when(repository.findReplyPreviews(List.of(2L, 1L), 3)).thenReturn(List.of(
                new ReplyRow(1L, 4L, 2, 2),
                new ReplyRow(1L, 3L, 2, 2)));
        when(repository.findByIdInFetchUser(List.of(4L, 3L))).thenReturn(List.of(firstReply, secondReply));
        when(repository.findReplyPreviews(List.of(4L, 3L), 1)).thenReturn(List.of(
                new ReplyRow(3L, 6L, 2, 2),
                new ReplyRow(4L, 7L, 0, 1)));

        var page = service.getComments(InteractionTargetType.POST, POST_ID, null, "newest", null, 15);

        var withReplies = page.items().getLast();
        assertThat(withReplies.getReplyCount()).isEqualTo(2);
        assertThat(withReplies.isHasMoreReplies()).isFalse();
        assertThat(withReplies.getReplies()).extracting(CommentResponseDto::getCommentId).containsExactly(4L, 3L);
        assertThat(withReplies.getReplies()).allSatisfy(reply -> {
            assertThat(reply.isHasMoreReplies()).isTrue();
            assertThat(reply.getReplies()).isNull();
        });
        assertThat(withReplies.getReplies()).extracting(CommentResponseDto::getReplyCount).containsExactly(0, 2);
        verify(repository).findReplyPreviews(List.of(4L, 3L), 1);
    }

    @Test
    void keepsReplyCursorDirectAndSummarizesOnlyTheRowsInTheResponse() {
        var parent = comment(3L, comment(1L, null));
        when(repository.findById(3L)).thenReturn(Optional.of(parent));
        when(repository.findByParentCommentIdAndTargetTypeAndTargetIdAndIdLessThanOrderByIdDesc(
                3L, "POST", POST_ID, Long.MAX_VALUE, PageRequest.of(0, 2)))
                .thenReturn(List.of(comment(6L, parent), comment(5L, parent)));
        when(repository.findReplyPreviews(List.of(6L), 1)).thenReturn(List.of(new ReplyRow(6L, 8L, 1, 1)));

        var page = service.getComments(null, null, 3L, "newest", null, 1);

        assertThat(page.items()).singleElement().satisfies(reply -> {
            assertThat(reply.getCommentId()).isEqualTo(6L);
            assertThat(reply.getParentCommentId()).isEqualTo(3L);
            assertThat(reply.getReplyCount()).isEqualTo(1);
            assertThat(reply.isHasMoreReplies()).isTrue();
            assertThat(reply.getReplies()).isNull();
        });
        assertThat(page.pagination().after()).isEqualTo(6L);
        assertThat(page.pagination().hasNext()).isTrue();
        verify(targetValidator).validateTargetExists(InteractionTargetType.POST, POST_ID);
    }

    private static Comment comment(Long id, Comment parent) {
        return Comment.builder().id(id).targetType("POST").targetId(POST_ID).parentComment(parent).build();
    }

    private record ReplyRow(Long parentId, Long commentId, int replyCount, int totalReplies)
            implements CommentRepository.ReplyPreview {
        @Override public Long getParentId() { return parentId; }
        @Override public Long getCommentId() { return commentId; }
        @Override public int getReplyCount() { return replyCount; }
        @Override public int getTotalReplies() { return totalReplies; }
    }
}
