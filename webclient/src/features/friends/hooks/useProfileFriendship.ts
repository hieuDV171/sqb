import { useMutation, useQueryClient } from '@tanstack/react-query';
import { FOLLOW_LIST_KEYS } from '@/features/profile/follow/hooks/useFollowLists';
import { toast } from '@/stores/useToastStore';
import { friendshipService } from '../services/friendshipService';
import { FRIEND_LIST_KEYS } from './useFriendLists';

export function useProfileFriendship(userId: number) {
  const queryClient = useQueryClient();
  const profileKey = ['userProfile', userId] as const;

  return useMutation({
    mutationFn: async (action: 'send' | 'unfriend') => {
      if (action === 'send') {
        const { data } = await friendshipService.sendFriendRequest({ addresseeId: userId });
        return data.status;
      }
      await friendshipService.unfriend(userId);
      return 'NONE' as const;
    },
    onSuccess: async (status, action) => {
      if (action === 'unfriend') toast.info('Đã hủy kết bạn');
      else toast.success(status === 'ACCEPTED' ? 'Hai bạn đã là bạn bè' : 'Đã gửi lời mời kết bạn');
      const refresh = [profileKey, ['userProfile', 'me'],
        ...[...FRIEND_LIST_KEYS, ...FOLLOW_LIST_KEYS].map((key) => [key])].map(
        (queryKey) => queryClient.invalidateQueries({ queryKey }),
      );
      if (action === 'unfriend' || status === 'ACCEPTED') {
        refresh.push(queryClient.resetQueries({ queryKey: ['profile-posts', userId], exact: true }));
      }
      await Promise.all(refresh);
    },
  });
}
