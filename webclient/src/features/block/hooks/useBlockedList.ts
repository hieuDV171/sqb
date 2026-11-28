import { useConnectionList } from '@/hooks/useConnectionList';
import { blockService } from '../services/blockService';

export const BLOCKED_USERS_KEY = 'blockedUsers';

export function useBlockedList() {
  return useConnectionList(BLOCKED_USERS_KEY, blockService.getBlockedUsers);
}
