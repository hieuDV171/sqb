import { axiosClient } from '@/api/axiosClient';
import type { GlobalResponse } from '@/types/response.types';
import type {
  FriendListResponseDto,
  FriendRequestReceivedListResponseDto,
  FriendRequestSentListResponseDto,
  FriendshipResponseDto,
  SendFriendRequestDto,
  AcceptFriendRequestDto,
  DeclineFriendRequestDto,
} from '../types/friendship.types';

export const friendshipService = {
  getMyFriends: async (
    cursor?: string | number,
    limit: number = 20
  ): Promise<GlobalResponse<FriendListResponseDto>> => {
    return axiosClient.get<unknown, GlobalResponse<FriendListResponseDto>>('/friendships', {
      params: {
        cursor: typeof cursor === 'string' ? cursor : undefined,
        after: typeof cursor === 'number' ? cursor : undefined,
        limit,
      },
    });
  },

  getReceivedFriendRequests: async (
    cursor?: string | number,
    limit: number = 20
  ): Promise<GlobalResponse<FriendRequestReceivedListResponseDto>> => {
    return axiosClient.get<unknown, GlobalResponse<FriendRequestReceivedListResponseDto>>(
      '/friendships/requests/received',
      {
        params: {
          cursor: typeof cursor === 'string' ? cursor : undefined,
          after: typeof cursor === 'number' ? cursor : undefined,
          limit,
        },
      }
    );
  },

  getSentFriendRequests: async (
    cursor?: string | number,
    limit: number = 20
  ): Promise<GlobalResponse<FriendRequestSentListResponseDto>> => {
    return axiosClient.get<unknown, GlobalResponse<FriendRequestSentListResponseDto>>(
      '/friendships/requests/sent',
      {
        params: {
          cursor: typeof cursor === 'string' ? cursor : undefined,
          after: typeof cursor === 'number' ? cursor : undefined,
          limit,
        },
      }
    );
  },

  sendFriendRequest: async (
    data: SendFriendRequestDto
  ): Promise<GlobalResponse<FriendshipResponseDto>> => {
    return axiosClient.post<unknown, GlobalResponse<FriendshipResponseDto>>(
      '/friendships/request',
      data
    );
  },

  acceptFriendRequest: async (
    data: AcceptFriendRequestDto
  ): Promise<GlobalResponse<FriendshipResponseDto>> => {
    return axiosClient.post<unknown, GlobalResponse<FriendshipResponseDto>>(
      '/friendships/accept',
      data
    );
  },

  declineFriendRequest: async (
    data: DeclineFriendRequestDto
  ): Promise<GlobalResponse<void>> => {
    return axiosClient.post<unknown, GlobalResponse<void>>(
      '/friendships/decline',
      data
    );
  },

  unfriend: async (friendId: number): Promise<GlobalResponse<void>> => {
    return axiosClient.delete<unknown, GlobalResponse<void>>(`/friendships/${friendId}`);
  },

  cancelSentFriendRequest: (receiverId: number): Promise<GlobalResponse<void>> =>
    axiosClient.delete<GlobalResponse<void>, GlobalResponse<void>>(`/friendships/requests/sent/${receiverId}`),
};
