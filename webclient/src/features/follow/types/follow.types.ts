import type { UserRole } from '@/features/auth/types/auth.types';
import type { CursorPagination } from '@/types/response.types';

export type FollowTab = 'following' | 'followers';

export interface FollowResponseDto {
  targetUserId: number;
  following: boolean;
  newFollowersCount: number;
  followedAt: string;
}

export interface UnfollowResponseDto {
  targetUserId: number;
  following: boolean;
  newFollowersCount: number;
}

export interface FollowingUserDto {
  userId: number;
  fullName: string;
  avatarUrl?: string | null;
  frameUrl?: string | null;
  role: UserRole;
  schoolFaculty?: string | null;
  code?: string | null;
  followedAt: string;
  isFollowingMe: boolean;
  isFriend: boolean;
}

export interface FollowingListResponseDto {
  nextCursor?: string | null;
  items: FollowingUserDto[];
  pagination: CursorPagination;
  totalFollowing: number;
}

export interface FollowerUserDto {
  userId: number;
  fullName: string;
  avatarUrl?: string | null;
  frameUrl?: string | null;
  role: UserRole;
  schoolFaculty?: string | null;
  code?: string | null;
  followedMeAt: string;
  followingBack: boolean;
  isFriend: boolean;
}

export interface FollowerListResponseDto {
  nextCursor?: string | null;
  items: FollowerUserDto[];
  pagination: CursorPagination;
  totalFollowers: number;
}
