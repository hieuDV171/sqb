import { useConnectionList } from '@/hooks/useConnectionList';
import { userService } from '../services/userService';

export function useFollowLists(open: boolean, active: 'following' | 'followers') {
  return {
    following: useConnectionList('followingList', userService.getFollowing, open && active === 'following'),
    followers: useConnectionList('followersList', userService.getFollowers, open && active === 'followers'),
  };
}

export function useBlockedList() {
  return useConnectionList('blockedUsers', userService.getBlockedUsers);
}

export function connectionDate(date: string) {
  const value = new Date(date);
  return Number.isNaN(value.getTime()) ? undefined : value.toLocaleDateString('vi-VN');
}
