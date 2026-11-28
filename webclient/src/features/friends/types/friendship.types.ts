import type { CursorPagination } from '@/types/response.types';

export type FriendsTab = 'friends' | 'received' | 'sent';
export type FriendshipStatus = 'NONE' | 'PENDING' | 'ACCEPTED' | 'DECLINED';

interface FriendRequestPerson {
  userId?: number | null;
  fullName: string;
  avatarUrl?: string | null;
  frameUrl?: string | null;
}

// Friendship DTOs
export interface SendFriendRequestDto {
  addresseeId: number;
}

export interface AcceptFriendRequestDto {
  requesterId: number;
}

export interface DeclineFriendRequestDto {
  requesterId: number;
}

export interface FriendshipResponseDto {
  requesterId: number;
  addresseeId: number;
  status: FriendshipStatus;
  createdAt: string;
  acceptedAt?: string | null;
}

export interface FriendDto {
  userId: number;
  fullName: string;
  avatarUrl?: string | null;
  frameUrl?: string | null;
  friendsSince: string;
  mutualFriendsCount?: number;
}

export interface FriendListResponseDto {
  nextCursor?: string | null;
  items: FriendDto[];
  pagination: CursorPagination;
  totalFriends: number;
}

export interface FriendRequestReceivedDto {
  requester: FriendRequestPerson;
  status: FriendshipStatus;
  createdAt: string;
  mutualFriendsCount?: number;
}

export interface FriendRequestReceivedListResponseDto {
  nextCursor?: string | null;
  items: FriendRequestReceivedDto[];
  pagination: CursorPagination;
  totalPending: number;
}

export interface FriendRequestSentDto {
  receiver: FriendRequestPerson;
  status: FriendshipStatus;
  createdAt: string;
  mutualFriendsCount?: number;
}

export interface FriendRequestSentListResponseDto {
  nextCursor?: string | null;
  items: FriendRequestSentDto[];
  pagination: CursorPagination;
  totalSent: number;
}
