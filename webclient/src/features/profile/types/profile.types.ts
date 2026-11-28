import type { FriendshipStatus } from '@/features/friends/types/friendship.types';
import type { UserRole } from '@/features/auth/types/auth.types';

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
