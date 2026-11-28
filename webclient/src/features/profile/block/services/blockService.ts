import { axiosClient } from '@/api/axiosClient';
import type { GlobalResponse } from '@/types/response.types';
import type {
  BlockedListResponseDto,
  BlockResponseDto,
  UnblockResponseDto,
} from '../types/block.types';

export const blockService = {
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
