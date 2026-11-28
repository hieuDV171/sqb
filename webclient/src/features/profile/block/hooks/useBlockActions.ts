import { useMutation, useQueryClient } from '@tanstack/react-query';
import { FOLLOW_LIST_KEYS } from '@/features/profile/follow/hooks/useFollowLists';
import { FRIEND_LIST_KEYS } from '@/features/friends/hooks/useFriendLists';
import { toast } from '@/stores/useToastStore';
import { blockService } from '../services/blockService';
import { BLOCKED_USERS_KEY } from './useBlockedList';

export function useBlockUser(targetUserId: number, targetUserName: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: () => blockService.blockUser(targetUserId),
    onSuccess: () => {
      toast.success(`Đã chặn ${targetUserName}`);
      for (const key of [BLOCKED_USERS_KEY, 'userProfile', ...FOLLOW_LIST_KEYS,
        ...FRIEND_LIST_KEYS, 'activity-feeds', 'post-detail']) {
        void queryClient.invalidateQueries({ queryKey: [key] });
      }
      queryClient.removeQueries({ queryKey: ['profile-posts', targetUserId], type: 'inactive' });
      void queryClient.resetQueries({ queryKey: ['profile-posts', targetUserId], type: 'active' });
    },
  });
}

export function useUnblockUser() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: blockService.unblockUser,
    onSuccess: async (_, id) => {
      toast.success('Đã bỏ chặn người dùng');
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: [BLOCKED_USERS_KEY] }),
        queryClient.invalidateQueries({ queryKey: ['userProfile', id] }),
        queryClient.invalidateQueries({ queryKey: ['profile-posts', id] }),
        queryClient.invalidateQueries({ queryKey: ['activity-feeds'] }),
      ]);
    },
  });
}
