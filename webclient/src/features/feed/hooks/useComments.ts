import { useInfiniteQuery, useMutation, useQueryClient, type InfiniteData } from '@tanstack/react-query';
import { commentService, type CreateCommentRequest } from '../services/commentService';
import type { CommentResponseDto, PostResponseDto } from '../types/post.types';
import type { CursorResponse } from '@/types/response.types';
import type { ActivityFeedItemDto } from '../types/feed.types';
import { useToastStore } from '@/stores/useToastStore';
import { getAuthEventMarker, useAuthStore } from '@/features/auth/stores/useAuthStore';

export function useComments(targetType: 'POST' | 'COMMENT' | 'SESSION', targetId: number) {
  const queryClient = useQueryClient();
  const { addToast } = useToastStore();

  const queryKey = ['comments', targetType, targetId];

  const commentsQuery = useInfiniteQuery({
    queryKey,
    queryFn: async ({ pageParam }) => {
      const res = await commentService.getComments({
        targetType,
        targetId,
        sort: 'newest',
        after: pageParam as number | undefined,
        limit: 15,
      });
      return res.data;
    },
    initialPageParam: undefined as number | undefined,
    getNextPageParam: (lastPage) => {
      if (lastPage?.pagination?.hasNext && lastPage?.pagination?.after) {
        return lastPage.pagination.after;
      }
      return undefined;
    },
    staleTime: 1000 * 20,
  });

  const comments: CommentResponseDto[] =
    commentsQuery.data?.pages.flatMap((page) => page?.items || []) || [];

  const createCommentMutation = useMutation({
    mutationFn: (data: Omit<CreateCommentRequest, 'targetType' | 'targetId'> & { parentCommentId?: number }) =>
      commentService.createComment({
        targetType,
        targetId,
        content: data.content,
        parentCommentId: data.parentCommentId,
        mediaUrl: data.mediaUrl,
      }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey });
      void queryClient.invalidateQueries({ queryKey: ['comment-replies', targetType, targetId] });

      if (targetType === 'SESSION') {
        void queryClient.invalidateQueries({ queryKey: ['practice-catalog'] });
        void queryClient.invalidateQueries({ queryKey: ['my-submissions'] });
      }
      if (targetType === 'POST') {
        void queryClient.invalidateQueries({ queryKey: ['lecture-videos'] });
        void queryClient.invalidateQueries({ queryKey: ['profile-posts'] });
        queryClient.setQueriesData<InfiniteData<CursorResponse<ActivityFeedItemDto>>>(
          { queryKey: ['activity-feeds'] },
          (oldData) => {
            if (!oldData) return oldData;
            return {
              ...oldData,
              pages: oldData.pages.map((page) => ({
                ...page,
                items: page.items.map((item) => {
                  if (item.targetType === 'POST' && item.targetId === targetId) {
                    return {
                      ...item,
                      content: {
                        ...item.content,
                        commentCount: (item.content.commentCount || 0) + 1,
                      },
                    };
                  }
                  return item;
                }),
              })),
            };
          }
        );
        queryClient.setQueryData<PostResponseDto>(['post-detail', targetId], (current) =>
          current ? { ...current, commentCount: current.commentCount + 1 } : current
        );
      }
    },
  });

  const deleteCommentMutation = useMutation({
    mutationFn: (commentId: number) => commentService.deleteComment(commentId),
    onMutate: () => ({ userId: useAuthStore.getState().user?.id, marker: getAuthEventMarker() }),
    onSuccess: async (_response, _commentId, session) => {
      if (!session || session.userId !== useAuthStore.getState().user?.id || session.marker !== getAuthEventMarker()) return;

      const relatedKeys = [queryKey, ['comment-context', targetType, targetId], ['comment-replies', targetType, targetId]];
      if (targetType === 'POST') {
        relatedKeys.push(['post-detail', targetId], ['lecture-videos'], ['profile-posts']);
      } else if (targetType === 'SESSION') {
        relatedKeys.push(['practice-catalog'], ['my-submissions'],
          ['my-submission-detail', targetId], ['practiceSession', targetId]);
      }
      addToast({
        type: 'success',
        title: 'Thành công',
        message: 'Đã xóa bình luận!',
      });
      await Promise.all([
        ...relatedKeys.map((key) => queryClient.invalidateQueries({ queryKey: key })),
        queryClient.invalidateQueries({ queryKey: ['activity-feeds', session.userId], refetchType: 'all' }),
      ]);
    },
  });

  return {
    comments,
    isLoading: commentsQuery.isLoading,
    isLoadingError: commentsQuery.isLoadingError,
    commentsQuery,
    createComment: createCommentMutation.mutateAsync,
    isCreating: createCommentMutation.isPending,
    deleteComment: deleteCommentMutation.mutate,
    deleteError: deleteCommentMutation.error,
    failedDeleteId: deleteCommentMutation.isError ? deleteCommentMutation.variables : undefined,
    isDeleting: deleteCommentMutation.isPending,
    refetch: commentsQuery.refetch,
  };
}


export function useCommentReplies(targetType: 'POST' | 'COMMENT' | 'SESSION', targetId: number, parentCommentId: number, enabled: boolean) {
  return useInfiniteQuery({
    queryKey: ['comment-replies', targetType, targetId, parentCommentId],
    queryFn: async ({ pageParam }) => (await commentService.getComments({
      parentCommentId, sort: 'newest', after: pageParam,
    })).data,
    initialPageParam: undefined as number | undefined,
    getNextPageParam: (page, _pages, _previous, params) => {
      const after = page.pagination?.after;
      return page.pagination?.hasNext && after != null && !params.includes(after) ? after : undefined;
    },
    enabled,
  });
}
