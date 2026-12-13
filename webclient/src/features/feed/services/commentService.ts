import { axiosClient } from '@/api/axiosClient';
import type { CursorResponse, GlobalResponse } from '@/types/response.types';
import type { CommentResponseDto } from '../types/post.types';

export interface CreateCommentRequest {
  targetType: 'POST' | 'COMMENT' | 'QUESTION' | 'SESSION';
  targetId: number;
  content: string;
  parentCommentId?: number;
  mediaUrl?: string;
}

export interface UpdateCommentRequest {
  content: string;
  mediaUrl?: string;
}

export const commentService = {
  getContext: (commentId: number, signal: AbortSignal) =>
    axiosClient.get<unknown, GlobalResponse<CommentResponseDto[]>>(`/comments/${commentId}/context`, { signal }),

  /**
   * Tạo bình luận mới cho bài viết hoặc trả lời một bình luận khác
   * POST /api/v1/comments
   */
  createComment: async (data: CreateCommentRequest): Promise<GlobalResponse<CommentResponseDto>> => {
    return axiosClient.post<unknown, GlobalResponse<CommentResponseDto>>('/comments', data);
  },

  /**
   * Lấy danh sách bình luận (Cursor Pagination)
   * GET /api/v1/comments
   */
  getComments: async (params: {
    targetType?: 'POST' | 'COMMENT' | 'QUESTION' | 'SESSION';
    targetId?: number;
    parentCommentId?: number;
    sort?: 'newest' | 'oldest';
    after?: number;
    limit?: number;
  }): Promise<GlobalResponse<CursorResponse<CommentResponseDto>>> => {
    return axiosClient.get<unknown, GlobalResponse<CursorResponse<CommentResponseDto>>>('/comments', {
      params: {
        target_type: params.targetType,
        target_id: params.targetId,
        parent_comment_id: params.parentCommentId,
        sort: params.sort || 'newest',
        after: params.after,
        limit: params.limit || 20,
      },
    });
  },

  /**
   * Cập nhật nội dung bình luận
   * PUT /api/v1/comments/{commentId}
   */
  updateComment: async (
    commentId: number,
    data: UpdateCommentRequest
  ): Promise<GlobalResponse<CommentResponseDto>> => {
    return axiosClient.put<unknown, GlobalResponse<CommentResponseDto>>(
      `/comments/${commentId}`,
      data
    );
  },

  /**
   * Xóa bình luận
   * DELETE /api/v1/comments/{commentId}
   */
  deleteComment: async (commentId: number): Promise<GlobalResponse<void>> => {
    return axiosClient.delete<unknown, GlobalResponse<void>>(`/comments/${commentId}`);
  },
};
