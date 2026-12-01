import type { AuthorDto, MediaItem, PostType, PostVisibility } from './post.types';

export type ActionType =
  | 'CREATED_POST'
  | 'PUBLISHED_LECTURE_VIDEO'
  | 'LEADERBOARD_HONOR_PUBLISHED'
  | 'SESSION_RESOLVED_APPROVED'
  | 'EARNED_BADGE'
  | 'REACHED_MILESTONE';

export interface ActivityFeedContent {
  title?: string;
  description?: string;
  mediaUrl?: string;
  badgeName?: string;
  badgeIconUrl?: string;
  cosmeticName?: string;
  subjectCode?: string;
  subjectName?: string;
  visibility?: PostVisibility;
  duration?: string;
  reactCount?: number;
  commentCount?: number;
  reactedByMe?: boolean;
  myReaction?: 'LIKE' | 'LOVE' | 'WOW' | null;
  reactionCounts?: Record<string, number>;
  lecturerNote?: string;
  canEditLecturerNote?: boolean;
  notedLecturer?: AuthorDto;
  sessionId?: number;
  pointsEarned?: number;
  streakCount?: number;
  // Metadata cho bài viết
  mediaUrls?: MediaItem[];
  postType?: PostType;
  period?: 'MONTHLY' | 'SEMESTER_END';
}

export type ActivityFeedTargetType =
  | 'POST'
  | 'SESSION'
  | 'BADGE'
  | 'COSMETIC'
  | 'USER'
  | 'SUBJECT';

export interface ActivityFeedItemDto {
  feedId: number;
  targetType: ActivityFeedTargetType;
  targetId: number;
  actionType: ActionType;
  actor: AuthorDto;
  content: ActivityFeedContent;
  createdAt: string;
  weight?: number;
}

export interface NewFeedCountResponseDto {
  newCount: number;
}
