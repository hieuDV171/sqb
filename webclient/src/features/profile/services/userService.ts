import { axiosClient } from '@/api/axiosClient';
import type { GlobalResponse } from '@/types/response.types';
import type {
  ProfileResponse,
  AccountDeletionResponse,
  UpdateProfileRequest,
  FollowingListResponseDto,
  FollowerListResponseDto,
  FollowResponseDto,
  UnfollowResponseDto,
  RelationshipStatsResponseDto,
  BlockedListResponseDto,
  BlockResponseDto,
  UnblockResponseDto,
} from '../types/profile.types';

export const userService = {
  // ==================== USER PROFILE ====================
  getMyProfile: async (): Promise<GlobalResponse<ProfileResponse>> => {
    return axiosClient.get<unknown, GlobalResponse<ProfileResponse>>('/users/me');
  },

  getUserProfile: async (userId: number): Promise<GlobalResponse<ProfileResponse>> => {
    return axiosClient.get<unknown, GlobalResponse<ProfileResponse>>(`/users/${userId}`);
  },

  updateMyProfile: async (
    data: UpdateProfileRequest
  ): Promise<GlobalResponse<ProfileResponse>> => {
    return axiosClient.put<unknown, GlobalResponse<ProfileResponse>>('/users/me', data);
  },

  getAccountDeletion: (signal?: AbortSignal) =>
    axiosClient.get<unknown, GlobalResponse<AccountDeletionResponse>>('/users/me/deletion', { signal }),

  requestAccountDeletion: () =>
    axiosClient.delete<unknown, GlobalResponse<AccountDeletionResponse>>('/users/me'),

  cancelAccountDeletion: () =>
    axiosClient.delete<unknown, GlobalResponse<AccountDeletionResponse>>('/users/me/deletion'),

  // ==================== FOLLOWS ====================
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

  getUserRelationshipStats: async (
    userId: number
  ): Promise<GlobalResponse<RelationshipStatsResponseDto>> => {
    return axiosClient.get<unknown, GlobalResponse<RelationshipStatsResponseDto>>(
      `/users/${userId}/relationship-stats`
    );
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

  // ==================== BLOCKS ====================
  blockUser: async (targetUserId: number): Promise<GlobalResponse<BlockResponseDto>> => {
    return axiosClient.post<unknown, GlobalResponse<BlockResponseDto>>(
      `/blocks/${targetUserId}`
    );
  },

  unblockUser: async (targetUserId: number): Promise<GlobalResponse<UnblockResponseDto>> => {
    return axiosClient.delete<unknown, GlobalResponse<UnblockResponseDto>>(
      `/blocks/${targetUserId}`
    );
  },

  getBlockedUsers: async (
    cursor?: string | number,
    limit: number = 20
  ): Promise<GlobalResponse<BlockedListResponseDto>> => {
    return axiosClient.get<unknown, GlobalResponse<BlockedListResponseDto>>('/blocks', {
      params: {
        cursor: typeof cursor === 'string' ? cursor : undefined,
        after: typeof cursor === 'number' ? cursor : undefined,
        limit,
      },
    });
  },
};
