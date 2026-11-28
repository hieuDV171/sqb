import { useConnectionList } from '@/hooks/useConnectionList';
import { followService } from '../services/followService';
import type { FollowTab } from '../types/follow.types';

const followListKeys = {
  following: 'followingList',
  followers: 'followersList',
} as const;

export const FOLLOW_LIST_KEYS = Object.values(followListKeys);

export function useFollowLists(open: boolean, active: FollowTab) {
  return {
    following: useConnectionList(followListKeys.following, followService.getFollowing, open && active === 'following'),
    followers: useConnectionList(followListKeys.followers, followService.getFollowers, open && active === 'followers'),
  };
}
