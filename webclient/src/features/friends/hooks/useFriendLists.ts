import { useConnectionList } from '@/hooks/useConnectionList';
import { friendshipService } from '../services/friendshipService';
import type { FriendsTab } from '../types/friendship.types';

const friendListKeys = { friends: 'myFriends', received: 'receivedRequests', sent: 'sentRequests' } as const;
export const FRIEND_LIST_KEYS = Object.values(friendListKeys);

export function useMyFriends(enabled = true) {
  return useConnectionList(friendListKeys.friends, friendshipService.getMyFriends, enabled);
}

export function useFriendLists(active: FriendsTab) {
  return {
    friends: useMyFriends(active === 'friends'),
    received: useConnectionList(friendListKeys.received, friendshipService.getReceivedFriendRequests, active === 'received', true),
    sent: useConnectionList(friendListKeys.sent, friendshipService.getSentFriendRequests, active === 'sent', true),
  };
}
