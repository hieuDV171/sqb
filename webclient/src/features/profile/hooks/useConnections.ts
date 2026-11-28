import { useConnectionList } from '@/hooks/useConnectionList';
import { userService } from '../services/userService';

export function useBlockedList() {
  return useConnectionList('blockedUsers', userService.getBlockedUsers);
}

export function connectionDate(date: string) {
  const value = new Date(date);
  return Number.isNaN(value.getTime()) ? undefined : value.toLocaleDateString('vi-VN');
}
