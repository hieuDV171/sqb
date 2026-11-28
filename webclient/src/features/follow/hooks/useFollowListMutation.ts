import { useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from '@/stores/useToastStore';
import { followService } from '../services/followService';
import { FOLLOW_LIST_KEYS } from './useFollowLists';

export function useFollowListMutation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({ id, following }: { id: number; following: boolean }) => {
      if (following) await followService.unfollowUser(id);
      else await followService.followUser(id);
    },
    onSuccess: async (_, { following }) => {
      toast.success(following ? 'Đã hủy theo dõi' : 'Đã theo dõi');
      await Promise.all([...FOLLOW_LIST_KEYS, 'userProfile'].map(
        (key) => queryClient.invalidateQueries({ queryKey: [key] }),
      ));
    },
  });
}
