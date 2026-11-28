import { axiosClient } from '@/api/axiosClient';
import type { GlobalResponse } from '@/types/response.types';
import type {
  ProfileResponse,
  UpdateProfileRequest,
  RelationshipStatsResponseDto,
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

  /** @deprecated Profile responses include relationship stats. */
  getUserRelationshipStats: async (
    userId: number
  ): Promise<GlobalResponse<RelationshipStatsResponseDto>> => {
    return axiosClient.get<unknown, GlobalResponse<RelationshipStatsResponseDto>>(
      `/users/${userId}/relationship-stats`
    );
  },
};
