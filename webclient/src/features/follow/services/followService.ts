import { axiosClient } from '@/api/axiosClient';
import type { GlobalResponse } from '@/types/response.types';
import type {
  FollowingListResponseDto,
  FollowerListResponseDto,
  FollowResponseDto,
  UnfollowResponseDto,
} from '../types/follow.types';

export const followService = {
  getFollowing: async (
    cursor?: string | number,
    limit: number = 20
  ): Promise<GlobalResponse<FollowingListResponseDto>> => {
    return axiosClient.get<unknown, GlobalResponse<FollowingListResponseDto>>('/follows/following', {
      params: {
        cursor: typeof cursor === 'string' ? cursor : undefined,
        after: typeof cursor === 'number' ? cursor : undefined,
        limit,
      },
    });
  },

  getFollowers: async (
    cursor?: string | number,
    limit: number = 20
  ): Promise<GlobalResponse<FollowerListResponseDto>> => {
    return axiosClient.get<unknown, GlobalResponse<FollowerListResponseDto>>('/follows/followers', {
      params: {
        cursor: typeof cursor === 'string' ? cursor : undefined,
        after: typeof cursor === 'number' ? cursor : undefined,
        limit,
      },
    });
  },

  followUser: async (targetUserId: number): Promise<GlobalResponse<FollowResponseDto>> => {
    return axiosClient.post<GlobalResponse<FollowResponseDto>, GlobalResponse<FollowResponseDto>>(
      `/follows/${targetUserId}`, undefined,
    );
  },

  unfollowUser: async (targetUserId: number): Promise<GlobalResponse<UnfollowResponseDto>> => {
    return axiosClient.delete<GlobalResponse<UnfollowResponseDto>, GlobalResponse<UnfollowResponseDto>>(
      `/follows/${targetUserId}`,
    );
  },
};
