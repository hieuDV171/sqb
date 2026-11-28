import type { CursorPagination } from '@/types/response.types';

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
