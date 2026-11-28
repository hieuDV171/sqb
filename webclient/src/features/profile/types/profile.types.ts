import type { FriendshipStatus } from '@/features/friends/types/friendship.types';
import type { UserRole } from '@/features/auth/types/auth.types';
import type { CursorPagination } from '@/types/response.types';

export type Gender = 'MALE' | 'FEMALE' | 'OTHER' | 'PREFER_NOT_TO_SAY';

export interface Relationship {
  isFriend: boolean;
  /** The profile owner follows the signed-in user. */
  isFollowing: boolean;
  /** The signed-in user follows the profile owner. */
  isFollowed: boolean;
  friendRequestStatus: FriendshipStatus;
}

export interface ProfileResponse {
  userId: number;
  email: string;
  fullName: string;
  avatarUrl?: string | null;
  coverUrl?: string | null;
  frameUrl?: string | null;
  gender?: Gender | null;
  dateOfBirth?: string | null;
  bio?: string | null;
  schoolFaculty?: string | null;
  major?: string | null;
  className?: string | null;
  studentLecturerCode?: string | null;
  role: UserRole;
  timezone?: string | null;
  profileCompleted: boolean;
  verified: boolean;
  hiddenChatPinConfigured?: boolean;

  // Counters & Gamification
  totalProposedQuestions: number;
  gamificationPoints: number;
  badgesCount: number;
  friendsCount: number;
  followersCount: number;
  followingCount: number;

  createdAt?: string | null;
  relationships?: Relationship | null;
}

export interface AccountDeletionResponse {
  scheduledFor: string | null;
  canCancel: boolean;
}

export interface UpdateProfileRequest {
  fullName?: string;
  avatarUrl?: string;
  coverUrl?: string;
  bio?: string;
  timezone?: string;
  gender?: Gender;
  dateOfBirth?: string; // YYYY-MM-DD
}

// Follow DTOs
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

export interface RelationshipStatsResponseDto {
  userId: number;
  counts: {
    followersCount: number;
    followingCount: number;
    friendsCount: number;
  };
  relationshipWithMe?: {
    isFollowing: boolean;
    isFollowedBy: boolean;
    isFriend: boolean;
    friendRequestStatus: FriendshipStatus;
    isBlocked: boolean;
  };
}

// Block DTOs
export interface BlockResponseDto {
  targetUserId: number;
  blockedAt: string;
}

export interface UnblockResponseDto {
  targetUserId: number;
}

export interface BlockedUserDto {
  userId: number;
  fullName: string;
  avatarUrl?: string | null;
  frameUrl?: string | null;
  blockedAt: string;
}

export interface BlockedListResponseDto {
  nextCursor?: string | null;
  items: BlockedUserDto[];
  pagination: CursorPagination;
  totalBlocked: number;
}
